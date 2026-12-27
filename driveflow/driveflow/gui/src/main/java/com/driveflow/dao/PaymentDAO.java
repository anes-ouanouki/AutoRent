package com.driveflow.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public class PaymentDAO {

    public int insert(Connection c, int contractId, BigDecimal amount, String method) throws SQLException {
        return (Integer) Db.one(c, """
                INSERT INTO payments (contract_id, amount, payment_method, payment_date, status)
                VALUES (?, ?, ?, clock_timestamp(), 'PAID') RETURNING payment_id
                """, contractId, amount, method).get("payment_id");
    }

    /** Same amount and method paid less than one minute ago. */
    public boolean isDuplicate(Connection c, int contractId, BigDecimal amount, String method) throws SQLException {
        return !Db.query(c, """
                SELECT 1 FROM payments
                WHERE contract_id = ? AND amount = ? AND payment_method = ? AND status = 'PAID'
                  AND payment_date > clock_timestamp()::timestamp - INTERVAL '1 minute'
                """, contractId, amount, method).isEmpty();
    }

    public List<Map<String, Object>> findByContract(Connection c, int contractId) throws SQLException {
        return Db.query(c, """
                SELECT payment_id, amount, payment_method, payment_date, status
                FROM payments WHERE contract_id = ? ORDER BY payment_date
                """, contractId);
    }
}
