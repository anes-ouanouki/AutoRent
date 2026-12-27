import java.sql.SQLException;
import java.util.*;

/** Java equivalent of views.sql (reads the database views). */
public final class Views {

    public static List<Map<String, Object>> vehicleDetails() throws SQLException {
        return Db.query("SELECT * FROM v_vehicle_details ORDER BY vehicle_id");
    }

    public static List<Map<String, Object>> activeRentals() throws SQLException {
        return Db.query("SELECT * FROM v_active_rentals ORDER BY expected_return");
    }

    public static List<Map<String, Object>> vehicleCurrentStatus() throws SQLException {
        return Db.query("SELECT * FROM v_vehicle_current_status ORDER BY vehicle_id");
    }

    public static List<Map<String, Object>> customerRentalHistory(int customerId) throws SQLException {
        return Db.query("SELECT * FROM v_customer_rental_history WHERE customer_id = ? ORDER BY start_time DESC",
                customerId);
    }

    public static List<Map<String, Object>> customerBalances() throws SQLException {
        return Db.query("SELECT * FROM v_customer_balances ORDER BY balance DESC");
    }

    public static List<Map<String, Object>> expiringInsurance() throws SQLException {
        return Db.query("SELECT * FROM v_expiring_insurance ORDER BY days_left");
    }
}
