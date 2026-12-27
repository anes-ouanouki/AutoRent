-- triggers.sql : business rules. Run after functions.sql.
-- A rejected operation raises an error (SQLState P0001 in Java).

-- 1. Validate reservation dates
CREATE OR REPLACE FUNCTION trg_validate_dates() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.end_time <= NEW.start_time THEN
        RAISE EXCEPTION 'End time must be after start time';
    END IF;

    IF NEW.allocation_type = 'RESERVATION' AND NEW.status = 'ACTIVE'
       AND (TG_OP = 'INSERT' OR NEW.start_time IS DISTINCT FROM OLD.start_time)
       AND NEW.start_time::date < CURRENT_DATE THEN
        RAISE EXCEPTION 'A reservation cannot start in the past';
    END IF;
    RETURN NEW;
END $$;

-- 2. Prevent overlapping allocations
CREATE OR REPLACE FUNCTION trg_prevent_overlap() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.status <> 'ACTIVE' THEN
        RETURN NEW;
    END IF;

    -- On update, only check if the period or vehicle changed, or it is reactivated
    IF TG_OP = 'UPDATE' THEN
        IF (NEW.vehicle_id, NEW.start_time, NEW.end_time, NEW.status)
           IS NOT DISTINCT FROM (OLD.vehicle_id, OLD.start_time, OLD.end_time, OLD.status) THEN
            RETURN NEW;
        END IF;
    END IF;

    -- Lock the vehicle so two users cannot book it at the same moment
    PERFORM 1 FROM vehicles WHERE vehicle_id = NEW.vehicle_id FOR NO KEY UPDATE;

    IF NEW.allocation_type = 'RESERVATION' AND EXISTS (
        SELECT 1 FROM vehicles WHERE vehicle_id = NEW.vehicle_id AND operational_status <> 'ACTIVE') THEN
        RAISE EXCEPTION 'Vehicle % is out of service or retired', NEW.vehicle_id;
    END IF;

    IF EXISTS (
        SELECT 1 FROM vehicle_allocations
        WHERE vehicle_id = NEW.vehicle_id
          AND allocation_id <> NEW.allocation_id
          AND status = 'ACTIVE'
          AND start_time < NEW.end_time
          AND end_time > NEW.start_time) THEN
        RAISE EXCEPTION 'Vehicle % is already booked during this period', NEW.vehicle_id;
    END IF;
    RETURN NEW;
END $$;

-- 3. Validate customer eligibility
CREATE OR REPLACE FUNCTION trg_validate_customer() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    c customers%ROWTYPE;
    a vehicle_allocations%ROWTYPE;
BEGIN
    SELECT * INTO c FROM customers WHERE customer_id = NEW.customer_id;
    SELECT * INTO a FROM vehicle_allocations WHERE allocation_id = NEW.allocation_id;

    IF a.allocation_type <> 'RESERVATION' THEN
        RAISE EXCEPTION 'A reservation needs a RESERVATION allocation';
    END IF;
    IF NOT c.is_active THEN
        RAISE EXCEPTION 'Customer account is inactive';
    END IF;
    IF c.blacklisted_at IS NOT NULL THEN
        RAISE EXCEPTION 'Customer is blacklisted: %', c.blacklist_reason;
    END IF;
    IF c.date_of_birth > a.start_time::date - INTERVAL '18 years' THEN
        RAISE EXCEPTION 'Customer must be at least 18 years old';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM driving_licenses
                   WHERE customer_id = NEW.customer_id AND expiry_date >= a.end_time::date) THEN
        RAISE EXCEPTION 'Customer has no driving license valid until the end of the rental';
    END IF;
    RETURN NEW;
END $$;

-- 4. Validate rental pickup
CREATE OR REPLACE FUNCTION trg_validate_pickup() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    r reservations%ROWTYPE;
    a vehicle_allocations%ROWTYPE;
    v vehicles%ROWTYPE;
BEGIN
    -- Updates that do not touch pickup data (e.g. the return) are allowed
    IF TG_OP = 'UPDATE' THEN
        IF (NEW.reservation_id, NEW.license_id, NEW.actual_pickup, NEW.pickup_mileage)
           IS NOT DISTINCT FROM (OLD.reservation_id, OLD.license_id, OLD.actual_pickup, OLD.pickup_mileage) THEN
            RETURN NEW;
        END IF;
    END IF;

    SELECT * INTO r FROM reservations WHERE reservation_id = NEW.reservation_id;
    SELECT * INTO a FROM vehicle_allocations WHERE allocation_id = r.allocation_id;
    SELECT * INTO v FROM vehicles WHERE vehicle_id = a.vehicle_id FOR NO KEY UPDATE;

    IF r.cancelled_at IS NOT NULL OR a.status <> 'ACTIVE' THEN
        RAISE EXCEPTION 'Reservation is cancelled or already closed';
    END IF;
    IF NEW.actual_pickup::date < a.start_time::date OR NEW.actual_pickup >= a.end_time THEN
        RAISE EXCEPTION 'Pickup is outside the reserved period';
    END IF;
    IF EXISTS (SELECT 1 FROM customers
               WHERE customer_id = r.customer_id AND (blacklisted_at IS NOT NULL OR NOT is_active)) THEN
        RAISE EXCEPTION 'Customer is blacklisted or inactive';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM driving_licenses
                   WHERE license_id = NEW.license_id
                     AND customer_id = r.customer_id
                     AND issue_date <= NEW.actual_pickup::date
                     AND expiry_date >= a.end_time::date) THEN
        RAISE EXCEPTION 'License does not belong to the customer or is not valid for this period';
    END IF;
    IF v.operational_status <> 'ACTIVE' THEN
        RAISE EXCEPTION 'Vehicle is out of service or retired';
    END IF;
    IF NEW.pickup_mileage < v.mileage THEN
        RAISE EXCEPTION 'Pickup mileage is lower than the vehicle mileage (%)', v.mileage;
    END IF;
    IF EXISTS (SELECT 1 FROM rental_contracts rc
               JOIN reservations r2        ON r2.reservation_id = rc.reservation_id
               JOIN vehicle_allocations a2 ON a2.allocation_id = r2.allocation_id
               WHERE a2.vehicle_id = v.vehicle_id AND rc.status = 'ACTIVE'
                 AND rc.contract_id <> NEW.contract_id) THEN
        RAISE EXCEPTION 'Vehicle has not been returned yet';
    END IF;
    RETURN NEW;
END $$;

-- 5. Cancellation: free the vehicle
CREATE OR REPLACE FUNCTION trg_cancel_reservation() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.cancelled_at IS NULL AND NEW.cancelled_at IS NOT NULL THEN
        IF EXISTS (SELECT 1 FROM rental_contracts WHERE reservation_id = NEW.reservation_id) THEN
            RAISE EXCEPTION 'Cannot cancel: the vehicle was already picked up';
        END IF;
        UPDATE vehicle_allocations SET status = 'CANCELLED' WHERE allocation_id = NEW.allocation_id;
    ELSIF OLD.cancelled_at IS NOT NULL AND NEW.cancelled_at IS NULL THEN
        RAISE EXCEPTION 'A cancelled reservation cannot be restored';
    END IF;
    RETURN NEW;
END $$;

-- 6. (extra) Return: close the allocation and update the mileage
CREATE OR REPLACE FUNCTION trg_complete_rental() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.status = 'ACTIVE' AND NEW.status = 'COMPLETED' THEN
        UPDATE vehicle_allocations a SET status = 'COMPLETED'
        FROM reservations r
        WHERE r.reservation_id = NEW.reservation_id AND a.allocation_id = r.allocation_id;

        UPDATE vehicles v SET mileage = NEW.return_mileage
        FROM reservations r JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
        WHERE r.reservation_id = NEW.reservation_id AND v.vehicle_id = a.vehicle_id;
    END IF;
    RETURN NEW;
END $$;

-- 7. (extra) Maintenance finished: free the vehicle
CREATE OR REPLACE FUNCTION trg_complete_maintenance() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.completed_at IS NOT NULL THEN
        UPDATE vehicle_allocations SET status = 'COMPLETED' WHERE allocation_id = NEW.allocation_id;
    END IF;
    RETURN NEW;
END $$;

-- Triggers on the same table and event fire in alphabetical order
CREATE OR REPLACE TRIGGER a_validate_dates BEFORE INSERT OR UPDATE ON vehicle_allocations
    FOR EACH ROW EXECUTE FUNCTION trg_validate_dates();
CREATE OR REPLACE TRIGGER b_prevent_overlap BEFORE INSERT OR UPDATE ON vehicle_allocations
    FOR EACH ROW EXECUTE FUNCTION trg_prevent_overlap();
CREATE OR REPLACE TRIGGER validate_customer BEFORE INSERT ON reservations
    FOR EACH ROW EXECUTE FUNCTION trg_validate_customer();
CREATE OR REPLACE TRIGGER validate_pickup BEFORE INSERT OR UPDATE ON rental_contracts
    FOR EACH ROW EXECUTE FUNCTION trg_validate_pickup();
CREATE OR REPLACE TRIGGER cancel_reservation AFTER UPDATE ON reservations
    FOR EACH ROW EXECUTE FUNCTION trg_cancel_reservation();
CREATE OR REPLACE TRIGGER complete_rental AFTER UPDATE ON rental_contracts
    FOR EACH ROW EXECUTE FUNCTION trg_complete_rental();
CREATE OR REPLACE TRIGGER complete_maintenance AFTER INSERT OR UPDATE ON maintenance
    FOR EACH ROW EXECUTE FUNCTION trg_complete_maintenance();
