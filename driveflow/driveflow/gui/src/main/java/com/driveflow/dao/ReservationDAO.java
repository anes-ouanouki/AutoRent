package com.driveflow.dao;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

public class ReservationDAO {

    private static final String SELECT = """
            SELECT r.reservation_id, r.customer_id, c.first_name || ' ' || c.last_name AS customer_name,
                   a.vehicle_id, v.registration_number, a.start_time, a.end_time, a.status,
                   r.agreed_daily_rate, rc.contract_id
            FROM reservations r
            JOIN vehicle_allocations a    ON a.allocation_id = r.allocation_id
            JOIN customers c              ON c.customer_id = r.customer_id
            JOIN vehicles v               ON v.vehicle_id = a.vehicle_id
            LEFT JOIN rental_contracts rc ON rc.reservation_id = r.reservation_id
            """;

    /** Copies the current vehicle prices into the reservation. */
    public int insert(Connection c, int allocationId, int customerId, int employeeId,
                      int vehicleId) throws SQLException {
        return (Integer) Db.one(c, """
                INSERT INTO reservations (allocation_id, customer_id, employee_id,
                    agreed_daily_rate, agreed_km_per_day, agreed_extra_km_rate)
                SELECT ?, ?, ?, daily_rate, included_km_per_day, extra_km_rate
                FROM vehicles WHERE vehicle_id = ?
                RETURNING reservation_id
                """, allocationId, customerId, employeeId, vehicleId).get("reservation_id");
    }

    public void applyVehiclePrices(Connection c, int reservationId, int vehicleId) throws SQLException {
        Db.update(c, """
                UPDATE reservations r SET agreed_daily_rate = v.daily_rate,
                    agreed_km_per_day = v.included_km_per_day, agreed_extra_km_rate = v.extra_km_rate
                FROM vehicles v WHERE v.vehicle_id = ? AND r.reservation_id = ?
                """, vehicleId, reservationId);
    }

    public void markCancelled(Connection c, int reservationId) throws SQLException {
        Db.update(c, "UPDATE reservations SET cancelled_at = LOCALTIMESTAMP WHERE reservation_id = ?", reservationId);
    }

    /** Locks the reservation until the end of the transaction. */
    public Map<String, Object> lock(Connection c, int reservationId) throws SQLException {
        return Db.one(c, """
                SELECT r.customer_id, r.allocation_id, a.vehicle_id, a.status
                FROM reservations r JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
                WHERE r.reservation_id = ?
                FOR UPDATE
                """, reservationId);
    }

    public boolean hasContract(Connection c, int reservationId) throws SQLException {
        return !Db.query(c, "SELECT 1 FROM rental_contracts WHERE reservation_id = ?", reservationId).isEmpty();
    }

    public boolean hasValidLicense(Connection c, int customerId, java.time.LocalDate until) throws SQLException {
        return !Db.query(c, "SELECT 1 FROM driving_licenses WHERE customer_id = ? AND expiry_date >= ?",
                customerId, until).isEmpty();
    }

    public Map<String, Object> findById(Connection c, int reservationId) throws SQLException {
        return Db.one(c, SELECT + "WHERE r.reservation_id = ?", reservationId);
    }

    /** Pass null to ignore a filter. Dates select reservations touching the period. */
    public List<Map<String, Object>> search(Connection c, String text, LocalDateTime from,
                                            LocalDateTime to) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE TRUE");
        List<Object> params = new ArrayList<>();
        if (text != null && !text.isBlank()) {
            sql.append(" AND (c.first_name || ' ' || c.last_name ILIKE ? OR v.registration_number ILIKE ?)");
            params.add("%" + text.trim() + "%");
            params.add("%" + text.trim() + "%");
        }
        if (from != null) {
            sql.append(" AND a.end_time > ?");
            params.add(from);
        }
        if (to != null) {
            sql.append(" AND a.start_time < ?");
            params.add(to);
        }
        sql.append(" ORDER BY a.start_time DESC");
        return Db.query(c, sql.toString(), params.toArray());
    }

    public List<Map<String, Object>> customerOptions(Connection c) throws SQLException {
        return Db.query(c, """
                SELECT customer_id AS id, last_name || ' ' || first_name || ' (' || national_id || ')' AS label
                FROM customers WHERE is_active ORDER BY label
                """);
    }
}
