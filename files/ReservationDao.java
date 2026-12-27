import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/** Create, search, reschedule and cancel reservations. */
public final class ReservationDao {

    private static final String SELECT = """
            SELECT r.reservation_id, r.customer_id, c.first_name || ' ' || c.last_name AS customer_name,
                   a.vehicle_id, v.registration_number, a.start_time, a.end_time, a.status,
                   r.agreed_daily_rate, r.cancelled_at, rc.contract_id
            FROM reservations r
            JOIN vehicle_allocations a    ON a.allocation_id = r.allocation_id
            JOIN customers c              ON c.customer_id = r.customer_id
            JOIN vehicles v               ON v.vehicle_id = a.vehicle_id
            LEFT JOIN rental_contracts rc ON rc.reservation_id = r.reservation_id
            """;

    /** Returns the new reservation id. The triggers reject overlaps and ineligible customers. */
    public static int create(int customerId, int vehicleId, int employeeId,
                             LocalDateTime start, LocalDateTime end) throws SQLException {
        return Db.transaction(c -> {
            int allocationId = (Integer) Db.one(c, """
                    INSERT INTO vehicle_allocations (vehicle_id, start_time, end_time, allocation_type)
                    VALUES (?, ?, ?, 'RESERVATION') RETURNING allocation_id
                    """, vehicleId, start, end).get("allocation_id");

            // Copies the current vehicle prices into the reservation
            return (Integer) Db.one(c, """
                    INSERT INTO reservations (allocation_id, customer_id, employee_id,
                        agreed_daily_rate, agreed_km_per_day, agreed_extra_km_rate)
                    SELECT ?, ?, ?, daily_rate, included_km_per_day, extra_km_rate
                    FROM vehicles WHERE vehicle_id = ?
                    RETURNING reservation_id
                    """, allocationId, customerId, employeeId, vehicleId).get("reservation_id");
        });
    }

    public static Map<String, Object> findById(int reservationId) throws SQLException {
        try (Connection c = Db.open()) {
            return Db.one(c, SELECT + "WHERE r.reservation_id = ?", reservationId);
        }
    }

    /**
     * Pass null to ignore a filter. "from" and "to" find reservations touching that period,
     * so this also feeds a calendar.
     */
    public static List<Map<String, Object>> search(String customerName, String registration,
                                                   LocalDateTime from, LocalDateTime to) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE TRUE");
        List<Object> params = new ArrayList<>();
        if (customerName != null) {
            sql.append(" AND c.first_name || ' ' || c.last_name ILIKE ?");
            params.add("%" + customerName + "%");
        }
        if (registration != null) {
            sql.append(" AND v.registration_number ILIKE ?");
            params.add("%" + registration + "%");
        }
        if (from != null) {
            sql.append(" AND a.end_time > ?");
            params.add(from);
        }
        if (to != null) {
            sql.append(" AND a.start_time < ?");
            params.add(to);
        }
        sql.append(" ORDER BY a.start_time");
        return Db.query(sql.toString(), params.toArray());
    }

    /** Changes the vehicle and/or the dates of a reservation that was not picked up yet. */
    public static void reschedule(int reservationId, int vehicleId,
                                  LocalDateTime start, LocalDateTime end) throws SQLException {
        Db.transaction(c -> {
            Map<String, Object> old = lockOpenReservation(c, reservationId);

            if (Db.query(c, "SELECT 1 FROM driving_licenses WHERE customer_id = ? AND expiry_date >= ?",
                    old.get("customer_id"), end.toLocalDate()).isEmpty()) {
                throw Db.rule("No driving license valid until the new end date");
            }

            // A different vehicle means its prices apply
            if (vehicleId != (Integer) old.get("vehicle_id")) {
                Db.update(c, """
                        UPDATE reservations r SET agreed_daily_rate = v.daily_rate,
                            agreed_km_per_day = v.included_km_per_day, agreed_extra_km_rate = v.extra_km_rate
                        FROM vehicles v WHERE v.vehicle_id = ? AND r.reservation_id = ?
                        """, vehicleId, reservationId);
            }
            return Db.update(c, """
                    UPDATE vehicle_allocations SET vehicle_id = ?, start_time = ?, end_time = ?
                    WHERE allocation_id = ?
                    """, vehicleId, start, end, old.get("allocation_id"));
        });
    }

    /** The database trigger frees the vehicle. */
    public static void cancel(int reservationId) throws SQLException {
        Db.transaction(c -> {
            lockOpenReservation(c, reservationId);
            return Db.update(c, "UPDATE reservations SET cancelled_at = LOCALTIMESTAMP WHERE reservation_id = ?",
                    reservationId);
        });
    }

    // Locks the reservation and checks that it is still active and not picked up
    private static Map<String, Object> lockOpenReservation(Connection c, int reservationId) throws SQLException {
        Map<String, Object> row = Db.one(c, """
                SELECT r.customer_id, r.allocation_id, a.vehicle_id, a.status
                FROM reservations r JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
                WHERE r.reservation_id = ?
                FOR UPDATE
                """, reservationId);
        if (!"ACTIVE".equals(row.get("status"))) throw Db.rule("Reservation is cancelled or closed");
        // Separate statement: it sees a pickup committed while we were waiting for the lock
        if (!Db.query(c, "SELECT 1 FROM rental_contracts WHERE reservation_id = ?", reservationId).isEmpty()) {
            throw Db.rule("The vehicle was already picked up");
        }
        return row;
    }
}
