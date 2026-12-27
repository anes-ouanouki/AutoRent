import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

/** Contracts, pickup, return, damages, final amount and payments. */
public final class RentalDao {

    public record Damage(String description, BigDecimal repairCost, BigDecimal customerCharge) {}

    public record Bill(int bookedDays, BigDecimal baseAmount, BigDecimal extraKmCharge, BigDecimal latePenalty,
                       BigDecimal damageCharges, BigDecimal total, BigDecimal paid, BigDecimal balance) {}

    /** Pickup: creates the rental contract and returns its id. */
    public static int pickup(int reservationId, int licenseId, int employeeId, int mileage) throws SQLException {
        return Db.transaction(c -> {
            // Lock the reservation so it cannot be cancelled during the pickup
            Db.one(c, "SELECT 1 FROM reservations WHERE reservation_id = ? FOR UPDATE", reservationId);
            return (Integer) Db.one(c, """
                    INSERT INTO rental_contracts
                        (reservation_id, license_id, pickup_employee_id, actual_pickup, pickup_mileage)
                    VALUES (?, ?, ?, LOCALTIMESTAMP, ?) RETURNING contract_id
                    """, reservationId, licenseId, employeeId, mileage).get("contract_id");
        });
    }

    /** Return: closes the contract and records damages (may be empty) in one transaction. */
    public static void processReturn(int contractId, int employeeId, int mileage,
                                     List<Damage> damages) throws SQLException {
        Db.transaction(c -> {
            int rows = Db.update(c, """
                    UPDATE rental_contracts SET status = 'COMPLETED', actual_return = LOCALTIMESTAMP,
                        return_mileage = ?, return_employee_id = ?
                    WHERE contract_id = ? AND status = 'ACTIVE'
                    """, mileage, employeeId, contractId);
            if (rows == 0) throw Db.rule("Contract not found or already returned");
            for (Damage d : damages) {
                insertDamage(c, contractId, employeeId, d);
            }
            return rows;
        });
    }

    /** For a damage noticed separately from the return. */
    public static int recordDamage(int contractId, int employeeId, Damage damage) throws SQLException {
        return Db.transaction(c -> insertDamage(c, contractId, employeeId, damage));
    }

    private static int insertDamage(Connection c, int contractId, int employeeId, Damage d) throws SQLException {
        return (Integer) Db.one(c, """
                INSERT INTO damage_reports (contract_id, employee_id, description, repair_cost, customer_charge)
                VALUES (?, ?, ?, ?, ?) RETURNING damage_id
                """, contractId, employeeId, d.description(), d.repairCost(), d.customerCharge()).get("damage_id");
    }

    public static Map<String, Object> contractDetails(int contractId) throws SQLException {
        try (Connection c = Db.open()) {
            return Db.one(c, """
                    SELECT rc.*, cu.first_name || ' ' || cu.last_name AS customer_name, cu.phone,
                           l.license_number, v.registration_number, a.start_time, a.end_time
                    FROM rental_contracts rc
                    JOIN reservations r        ON r.reservation_id = rc.reservation_id
                    JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
                    JOIN customers cu          ON cu.customer_id = r.customer_id
                    JOIN vehicles v            ON v.vehicle_id = a.vehicle_id
                    JOIN driving_licenses l    ON l.license_id = rc.license_id
                    WHERE rc.contract_id = ?
                    """, contractId);
        }
    }

    /** Price breakdown. It is an estimate while the car is still out. */
    public static Bill bill(int contractId) throws SQLException {
        try (Connection c = Db.open()) {
            Map<String, Object> row = Db.one(c, """
                    SELECT rental_duration_days(a.start_time, a.end_time) AS days,
                           rental_duration_days(a.start_time, a.end_time) * r.agreed_daily_rate AS base,
                           calc_extra_km_charge(rc.contract_id)   AS extra_km,
                           calc_late_penalty(rc.contract_id)      AS late,
                           COALESCE((SELECT SUM(customer_charge) FROM damage_reports d
                                     WHERE d.contract_id = rc.contract_id), 0) AS damages,
                           calc_total_rental_cost(rc.contract_id) AS total,
                           calc_remaining_balance(rc.contract_id) AS balance
                    FROM rental_contracts rc
                    JOIN reservations r        ON r.reservation_id = rc.reservation_id
                    JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
                    WHERE rc.contract_id = ?
                    """, contractId);
            BigDecimal total = (BigDecimal) row.get("total");
            BigDecimal balance = (BigDecimal) row.get("balance");
            return new Bill((Integer) row.get("days"), (BigDecimal) row.get("base"),
                    (BigDecimal) row.get("extra_km"), (BigDecimal) row.get("late"),
                    (BigDecimal) row.get("damages"), total, total.subtract(balance), balance);
        }
    }

    /**
     * Records a successful payment and returns its id.
     * Rejects overpayments and the same payment sent twice within one minute.
     * method: CASH, CARD, BANK_TRANSFER or CHEQUE
     */
    public static int recordPayment(int contractId, BigDecimal amount, String method) throws SQLException {
        return Db.transaction(c -> {
            // Lock the contract: two payments for it are processed one after the other
            Db.one(c, "SELECT 1 FROM rental_contracts WHERE contract_id = ? FOR UPDATE", contractId);

            if (!Db.query(c, """
                    SELECT 1 FROM payments
                    WHERE contract_id = ? AND amount = ? AND payment_method = ? AND status = 'PAID'
                      AND payment_date > clock_timestamp()::timestamp - INTERVAL '1 minute'
                    """, contractId, amount, method).isEmpty()) {
                throw Db.rule("Duplicate payment");
            }
            BigDecimal balance = (BigDecimal) Db.one(c,
                    "SELECT calc_remaining_balance(?) AS balance", contractId).get("balance");
            if (amount.compareTo(balance) > 0) {
                throw Db.rule("Amount is higher than the remaining balance: " + balance);
            }
            return (Integer) Db.one(c, """
                    INSERT INTO payments (contract_id, amount, payment_method, payment_date, status)
                    VALUES (?, ?, ?, clock_timestamp(), 'PAID') RETURNING payment_id
                    """, contractId, amount, method).get("payment_id");
        });
    }
}
