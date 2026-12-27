package com.driveflow.dao;

import java.sql.*;
import java.util.*;

public class RentalDAO {

    public int insert(Connection c, int reservationId, int licenseId, int employeeId,
                      int mileage) throws SQLException {
        return (Integer) Db.one(c, """
                INSERT INTO rental_contracts
                    (reservation_id, license_id, pickup_employee_id, actual_pickup, pickup_mileage, status)
                VALUES (?, ?, ?, LOCALTIMESTAMP, ?, 'ACTIVE') RETURNING contract_id
                """, reservationId, licenseId, employeeId, mileage).get("contract_id");
    }

    /** Returns false if the contract is not active. */
    public boolean close(Connection c, int contractId, int employeeId, int mileage) throws SQLException {
        return Db.update(c, """
                UPDATE rental_contracts SET status = 'COMPLETED', actual_return = LOCALTIMESTAMP,
                    return_mileage = ?, return_employee_id = ?
                WHERE contract_id = ? AND status = 'ACTIVE'
                """, mileage, employeeId, contractId) == 1;
    }

    public void lock(Connection c, int contractId) throws SQLException {
        Db.one(c, "SELECT 1 FROM rental_contracts WHERE contract_id = ? FOR UPDATE", contractId);
    }

    public List<Map<String, Object>> findActive(Connection c) throws SQLException {
        return Db.query(c, "SELECT * FROM v_active_rentals ORDER BY expected_return");
    }

    public Map<String, Object> details(Connection c, int contractId) throws SQLException {
        return Db.one(c, """
                SELECT rc.contract_id, rc.status, cu.first_name || ' ' || cu.last_name AS customer_name,
                       cu.phone, l.license_number, v.registration_number,
                       a.start_time, a.end_time, rc.actual_pickup, rc.actual_return,
                       rc.pickup_mileage, rc.return_mileage
                FROM rental_contracts rc
                JOIN reservations r        ON r.reservation_id = rc.reservation_id
                JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
                JOIN customers cu          ON cu.customer_id = r.customer_id
                JOIN vehicles v            ON v.vehicle_id = a.vehicle_id
                JOIN driving_licenses l    ON l.license_id = rc.license_id
                WHERE rc.contract_id = ?
                """, contractId);
    }

    /** Licenses of the customer who made this reservation. */
    public List<Map<String, Object>> licenseOptions(Connection c, int reservationId) throws SQLException {
        return Db.query(c, """
                SELECT l.license_id AS id, l.license_number || ' (expires ' || l.expiry_date || ')' AS label
                FROM driving_licenses l JOIN reservations r ON r.customer_id = l.customer_id
                WHERE r.reservation_id = ? ORDER BY l.expiry_date DESC
                """, reservationId);
    }

    public int vehicleMileage(Connection c, int reservationId) throws SQLException {
        return (Integer) Db.one(c, """
                SELECT v.mileage FROM reservations r
                JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
                JOIN vehicles v            ON v.vehicle_id = a.vehicle_id
                WHERE r.reservation_id = ?
                """, reservationId).get("mileage");
    }
}
