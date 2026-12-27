package com.driveflow.service;

import com.driveflow.dao.*;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.*;

public class PaymentService {
    private final PaymentDAO payments = new PaymentDAO();
    private final RentalDAO rentals = new RentalDAO();

    /** method: CASH, CARD, BANK_TRANSFER or CHEQUE */
    public int pay(int contractId, BigDecimal amount, String method) throws SQLException {
        if (amount.signum() <= 0) throw Db.rule("Amount must be positive");
        return Db.transaction(c -> {
            rentals.lock(c, contractId); // payments of one contract are processed one by one
            if (payments.isDuplicate(c, contractId, amount, method)) throw Db.rule("Duplicate payment");
            BigDecimal balance = (BigDecimal) Db.one(c,
                    "SELECT calc_remaining_balance(?) AS balance", contractId).get("balance");
            if (amount.compareTo(balance) > 0) {
                throw Db.rule("Amount is higher than the remaining balance: " + balance);
            }
            return payments.insert(c, contractId, amount, method);
        });
    }

    public List<Map<String, Object>> history(int contractId) throws SQLException {
        return Db.transaction(c -> payments.findByContract(c, contractId));
    }
}
