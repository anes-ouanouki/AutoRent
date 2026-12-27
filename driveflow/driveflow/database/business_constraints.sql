-- business_constraints.sql : rules enforced by table constraints.
-- Run AFTER the tables are created and BEFORE functions.sql. Safe to run again.
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Needed to cancel a reservation
ALTER TABLE reservations ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP;

-- Second protection against double booking (the trigger gives the readable message)
ALTER TABLE vehicle_allocations DROP CONSTRAINT IF EXISTS no_double_booking;
ALTER TABLE vehicle_allocations ADD CONSTRAINT no_double_booking
    EXCLUDE USING gist (vehicle_id WITH =, tsrange(start_time, end_time) WITH &&)
    WHERE (status = 'ACTIVE');

ALTER TABLE vehicle_allocations DROP CONSTRAINT IF EXISTS valid_period;
ALTER TABLE vehicle_allocations ADD CONSTRAINT valid_period CHECK (end_time > start_time);

ALTER TABLE rental_contracts DROP CONSTRAINT IF EXISTS valid_return;
ALTER TABLE rental_contracts ADD CONSTRAINT valid_return
    CHECK (actual_return >= actual_pickup AND return_mileage >= pickup_mileage);

ALTER TABLE rental_contracts DROP CONSTRAINT IF EXISTS complete_return_data;
ALTER TABLE rental_contracts ADD CONSTRAINT complete_return_data
    CHECK (status <> 'COMPLETED' OR
           (actual_return IS NOT NULL AND return_mileage IS NOT NULL AND return_employee_id IS NOT NULL));

ALTER TABLE payments DROP CONSTRAINT IF EXISTS positive_amount;
ALTER TABLE payments ADD CONSTRAINT positive_amount CHECK (amount > 0);

ALTER TABLE damage_reports DROP CONSTRAINT IF EXISTS positive_damage_amounts;
ALTER TABLE damage_reports ADD CONSTRAINT positive_damage_amounts
    CHECK (repair_cost >= 0 AND customer_charge >= 0);
