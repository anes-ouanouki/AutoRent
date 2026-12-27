import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;

/** Java equivalent of functions.sql (calls the database functions). */
public final class Functions {

    public static boolean isVehicleAvailable(int vehicleId, LocalDateTime start, LocalDateTime end) throws SQLException {
        return (Boolean) call("SELECT is_vehicle_available(?, ?, ?) AS result", vehicleId, start, end);
    }

    public static int rentalDurationDays(LocalDateTime start, LocalDateTime end) throws SQLException {
        return (Integer) call("SELECT rental_duration_days(?, ?) AS result", start, end);
    }

    public static BigDecimal extraKmCharge(int contractId) throws SQLException {
        return (BigDecimal) call("SELECT calc_extra_km_charge(?) AS result", contractId);
    }

    public static BigDecimal latePenalty(int contractId) throws SQLException {
        return (BigDecimal) call("SELECT calc_late_penalty(?) AS result", contractId);
    }

    public static BigDecimal totalRentalCost(int contractId) throws SQLException {
        return (BigDecimal) call("SELECT calc_total_rental_cost(?) AS result", contractId);
    }

    public static BigDecimal remainingBalance(int contractId) throws SQLException {
        return (BigDecimal) call("SELECT calc_remaining_balance(?) AS result", contractId);
    }

    private static Object call(String sql, Object... params) throws SQLException {
        return Db.query(sql, params).get(0).get("result");
    }
}
