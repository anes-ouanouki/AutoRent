package com.driveflow.service;

import com.driveflow.dao.Db;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Map;

/** Amounts are calculated by the functions in functions.sql. */
public class PricingService {

    public record Bill(BigDecimal base, BigDecimal extraKm, BigDecimal latePenalty, BigDecimal damages,
                       BigDecimal total, BigDecimal paid, BigDecimal balance) {}

    /** Price breakdown. It is an estimate while the car is still out. */
    public Bill bill(int contractId) throws SQLException {
        Map<String, Object> row = Db.transaction(c -> Db.one(c, """
                SELECT rental_duration_days(a.start_time, a.end_time) * r.agreed_daily_rate AS base,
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
                """, contractId));
        BigDecimal total = (BigDecimal) row.get("total");
        BigDecimal balance = (BigDecimal) row.get("balance");
        return new Bill((BigDecimal) row.get("base"), (BigDecimal) row.get("extra_km"),
                (BigDecimal) row.get("late"), (BigDecimal) row.get("damages"),
                total, total.subtract(balance), balance);
    }
}
