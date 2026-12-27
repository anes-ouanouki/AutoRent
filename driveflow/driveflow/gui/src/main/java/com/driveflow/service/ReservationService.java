package com.driveflow.service;

import com.driveflow.dao.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/** Reservation operations. Each method is one transaction. */
public class ReservationService {
    private final ReservationDAO reservations = new ReservationDAO();
    private final AllocationDAO allocations = new AllocationDAO();

    public int create(int customerId, int vehicleId, int employeeId,
                      LocalDateTime start, LocalDateTime end) throws SQLException {
        checkPeriod(start, end);
        return Db.transaction(c -> {
            int allocationId = allocations.insert(c, vehicleId, start, end);
            return reservations.insert(c, allocationId, customerId, employeeId, vehicleId);
        });
    }

    /** Changes the vehicle and/or dates of a reservation that was not picked up. */
    public void reschedule(int reservationId, int vehicleId,
                           LocalDateTime start, LocalDateTime end) throws SQLException {
        checkPeriod(start, end);
        Db.transaction(c -> {
            Map<String, Object> old = lockOpen(c, reservationId);
            if (!reservations.hasValidLicense(c, (Integer) old.get("customer_id"), end.toLocalDate())) {
                throw Db.rule("No driving license valid until the new end date");
            }
            if (vehicleId != (Integer) old.get("vehicle_id")) {
                reservations.applyVehiclePrices(c, reservationId, vehicleId);
            }
            allocations.reschedule(c, (Integer) old.get("allocation_id"), vehicleId, start, end);
            return null;
        });
    }

    public void cancel(int reservationId) throws SQLException {
        Db.transaction(c -> {
            lockOpen(c, reservationId);
            reservations.markCancelled(c, reservationId);
            return null;
        });
    }

    public Map<String, Object> findById(int reservationId) throws SQLException {
        return Db.transaction(c -> reservations.findById(c, reservationId));
    }

    public List<Map<String, Object>> search(String text, LocalDateTime from, LocalDateTime to) throws SQLException {
        return Db.transaction(c -> reservations.search(c, text, from, to));
    }

    public List<Map<String, Object>> availableVehicles(LocalDateTime start, LocalDateTime end) throws SQLException {
        checkPeriod(start, end);
        return Db.transaction(c -> allocations.findAvailableVehicles(c, start, end));
    }

    public List<Map<String, Object>> customerOptions() throws SQLException {
        return Db.transaction(reservations::customerOptions);
    }

    public List<Map<String, Object>> vehicleOptions() throws SQLException {
        return Db.transaction(allocations::vehicleOptions);
    }

    private Map<String, Object> lockOpen(Connection c, int reservationId) throws SQLException {
        Map<String, Object> row = reservations.lock(c, reservationId);
        if (!"ACTIVE".equals(row.get("status"))) throw Db.rule("Reservation is cancelled or closed");
        if (reservations.hasContract(c, reservationId)) throw Db.rule("The vehicle was already picked up");
        return row;
    }

    private void checkPeriod(LocalDateTime start, LocalDateTime end) throws SQLException {
        if (!end.isAfter(start)) throw Db.rule("End must be after start");
    }
}
