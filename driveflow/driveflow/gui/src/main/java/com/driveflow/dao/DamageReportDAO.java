package com.driveflow.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public class DamageReportDAO {

    public int insert(Connection c, int contractId, int employeeId, String description,
                      BigDecimal repairCost, BigDecimal customerCharge) throws SQLException {
        return (Integer) Db.one(c, """
                INSERT INTO damage_reports (contract_id, employee_id, description, repair_cost, customer_charge, reported_at)
                VALUES (?, ?, ?, ?, ?, LOCALTIMESTAMP) RETURNING damage_id
                """, contractId, employeeId, description, repairCost, customerCharge).get("damage_id");
    }

    public List<Map<String, Object>> findByContract(Connection c, int contractId) throws SQLException {
        return Db.query(c, """
                SELECT damage_id, description, repair_cost, customer_charge, reported_at
                FROM damage_reports WHERE contract_id = ? ORDER BY reported_at
                """, contractId);
    }
}
