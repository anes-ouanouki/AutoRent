package com.driveflow.service;

import com.driveflow.dao.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

/** Contracts, pickup, return and damages. */
public class RentalService {
    private final RentalDAO rentals = new RentalDAO();
    private final ReservationDAO reservations = new ReservationDAO();
    private final DamageReportDAO damages = new DamageReportDAO();

    public record Damage(String description, BigDecimal repairCost, BigDecimal customerCharge) {}

    /** Creates the rental contract. The pickup trigger validates it. */
    public int pickup(int reservationId, int licenseId, int employeeId, int mileage) throws SQLException {
        return Db.transaction(c -> {
            reservations.lock(c, reservationId); // no cancellation during the pickup
            return rentals.insert(c, reservationId, licenseId, employeeId, mileage);
        });
    }

    /** Closes the contract and records the damage (may be null) together. */
    public void processReturn(int contractId, int employeeId, int mileage, Damage damage) throws SQLException {
        Db.transaction(c -> {
            if (!rentals.close(c, contractId, employeeId, mileage)) {
                throw Db.rule("Contract not found or already returned");
            }
            if (damage != null) insert(c, contractId, employeeId, damage);
            return null;
        });
    }

    public int recordDamage(int contractId, int employeeId, Damage damage) throws SQLException {
        return Db.transaction(c -> insert(c, contractId, employeeId, damage));
    }

    public List<Map<String, Object>> activeRentals() throws SQLException {
        return Db.transaction(rentals::findActive);
    }

    public Map<String, Object> contractDetails(int contractId) throws SQLException {
        return Db.transaction(c -> rentals.details(c, contractId));
    }

    public List<Map<String, Object>> damagesOf(int contractId) throws SQLException {
        return Db.transaction(c -> damages.findByContract(c, contractId));
    }

    public List<Map<String, Object>> licenseOptions(int reservationId) throws SQLException {
        return Db.transaction(c -> rentals.licenseOptions(c, reservationId));
    }

    public int vehicleMileage(int reservationId) throws SQLException {
        return Db.transaction(c -> rentals.vehicleMileage(c, reservationId));
    }

    private int insert(Connection c, int contractId, int employeeId, Damage d) throws SQLException {
        if (d.description() == null || d.description().isBlank()) throw Db.rule("Describe the damage");
        return damages.insert(c, contractId, employeeId, d.description(), d.repairCost(), d.customerCharge());
    }
}
