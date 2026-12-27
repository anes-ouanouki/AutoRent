package com.driveflow.dao;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

public class AllocationDAO {

    public int insert(Connection c, int vehicleId, LocalDateTime start, LocalDateTime end) throws SQLException {
        return (Integer) Db.one(c, """
                INSERT INTO vehicle_allocations (vehicle_id, start_time, end_time, allocation_type, status)
                VALUES (?, ?, ?, 'RESERVATION', 'ACTIVE') RETURNING allocation_id
                """, vehicleId, start, end).get("allocation_id");
    }

    public void reschedule(Connection c, int allocationId, int vehicleId,
                           LocalDateTime start, LocalDateTime end) throws SQLException {
        Db.update(c, "UPDATE vehicle_allocations SET vehicle_id = ?, start_time = ?, end_time = ? WHERE allocation_id = ?",
                vehicleId, start, end, allocationId);
    }

    public List<Map<String, Object>> findAvailableVehicles(Connection c, LocalDateTime start,
                                                           LocalDateTime end) throws SQLException {
        return Db.query(c, """
                SELECT vehicle_id, brand, model, category, registration_number, transmission, daily_rate
                FROM v_vehicle_details
                WHERE is_vehicle_available(vehicle_id, ?, ?)
                ORDER BY daily_rate
                """, start, end);
    }

    /** id and label of the vehicles that can be rented, for drop-down lists. */
    public List<Map<String, Object>> vehicleOptions(Connection c) throws SQLException {
        return Db.query(c, """
                SELECT vehicle_id AS id, registration_number || ' - ' || brand || ' ' || model AS label
                FROM v_vehicle_details WHERE operational_status = 'ACTIVE' ORDER BY label
                """);
    }
}
