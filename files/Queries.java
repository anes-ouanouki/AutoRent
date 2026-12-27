import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

/** Java equivalent of queries.sql. */
public final class Queries {

    // 1. Monthly revenue (money actually received)
    public static List<Map<String, Object>> monthlyRevenue() throws SQLException {
        return Db.query("""
            SELECT TO_CHAR(payment_date, 'YYYY-MM') AS month, SUM(amount) AS revenue
            FROM payments
            WHERE status = 'PAID'
            GROUP BY month
            ORDER BY month
            """);
    }

    // 2. Most rented vehicles (top 10)
    public static List<Map<String, Object>> mostRentedVehicles() throws SQLException {
        return Db.query("""
            SELECT d.vehicle_id, d.brand, d.model, d.registration_number, COUNT(*) AS times_rented
            FROM rental_contracts rc
            JOIN reservations r        ON r.reservation_id = rc.reservation_id
            JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
            JOIN v_vehicle_details d   ON d.vehicle_id = a.vehicle_id
            GROUP BY d.vehicle_id, d.brand, d.model, d.registration_number
            ORDER BY times_rented DESC, d.vehicle_id
            LIMIT 10
            """);
    }

    // 3. Vehicles available for a period
    public static List<Map<String, Object>> availableVehicles(LocalDateTime start, LocalDateTime end) throws SQLException {
        return Db.query("""
            SELECT vehicle_id, brand, model, category, registration_number, daily_rate
            FROM v_vehicle_details
            WHERE is_vehicle_available(vehicle_id,
                      ?,
                      ?)
            ORDER BY daily_rate
            """, start, end);
    }

    // 4. Overdue rentals
    public static List<Map<String, Object>> overdueRentals() throws SQLException {
        return Db.query("""
            SELECT contract_id, customer_name, phone, registration_number, expected_return,
                   LOCALTIMESTAMP - expected_return AS late_by,
                   calc_late_penalty(contract_id)   AS current_penalty
            FROM v_active_rentals
            WHERE is_overdue
            ORDER BY expected_return
            """);
    }

    // 5. Customers with outstanding payments
    public static List<Map<String, Object>> outstandingPayments() throws SQLException {
        return Db.query("""
            SELECT customer_id, customer_name, phone, total_charged, total_paid, balance
            FROM v_customer_balances
            WHERE balance > 0
            ORDER BY balance DESC
            """);
    }

    // 6. Vehicle utilization rate over the last 90 days (% of time rented)
    public static List<Map<String, Object>> utilizationRate() throws SQLException {
        return Db.query("""
            SELECT v.vehicle_id, v.registration_number,
                   ROUND(100 * COALESCE(SUM(EXTRACT(EPOCH FROM
                         LEAST(COALESCE(rc.actual_return, LOCALTIMESTAMP), LOCALTIMESTAMP)
                         - GREATEST(rc.actual_pickup, LOCALTIMESTAMP - INTERVAL '90 days')))
                         FILTER (WHERE rc.contract_id IS NOT NULL), 0)
                         / (90 * 86400), 2) AS utilization_percent
            FROM vehicles v
            LEFT JOIN vehicle_allocations a ON a.vehicle_id = v.vehicle_id
            LEFT JOIN reservations r        ON r.allocation_id = a.allocation_id
            LEFT JOIN rental_contracts rc   ON rc.reservation_id = r.reservation_id
                 AND COALESCE(rc.actual_return, LOCALTIMESTAMP) > LOCALTIMESTAMP - INTERVAL '90 days'
            WHERE v.operational_status <> 'RETIRED'
            GROUP BY v.vehicle_id
            ORDER BY utilization_percent DESC
            """);
    }

    // 7. Maintenance expenses per vehicle
    public static List<Map<String, Object>> maintenanceExpenses() throws SQLException {
        return Db.query("""
            SELECT v.vehicle_id, v.registration_number,
                   COUNT(*) AS interventions, SUM(m.cost) AS total_cost
            FROM maintenance m
            JOIN vehicle_allocations a ON a.allocation_id = m.allocation_id
            JOIN vehicles v            ON v.vehicle_id = a.vehicle_id
            WHERE a.status <> 'CANCELLED'
            GROUP BY v.vehicle_id
            ORDER BY total_cost DESC
            """);
    }

    // 8. Revenue by vehicle category
    public static List<Map<String, Object>> revenueByCategory() throws SQLException {
        return Db.query("""
            SELECT d.category, SUM(p.amount) AS revenue
            FROM payments p
            JOIN rental_contracts rc   ON rc.contract_id = p.contract_id
            JOIN reservations r        ON r.reservation_id = rc.reservation_id
            JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
            JOIN v_vehicle_details d   ON d.vehicle_id = a.vehicle_id
            WHERE p.status = 'PAID'
            GROUP BY d.category
            ORDER BY revenue DESC
            """);
    }

    // 9. Insurance expiration (expired or within 30 days)
    public static List<Map<String, Object>> insuranceExpiration() throws SQLException {
        return Db.query("""
            SELECT * FROM v_expiring_insurance
            ORDER BY days_left
            """);
    }

    // 10. Average rental duration in days (completed rentals)
    public static List<Map<String, Object>> averageRentalDuration() throws SQLException {
        return Db.query("""
            SELECT ROUND(AVG(rental_duration_days(actual_pickup, actual_return)), 2) AS average_days
            FROM rental_contracts
            WHERE status = 'COMPLETED'
            """);
    }
}
