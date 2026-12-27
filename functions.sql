-- functions.sql : reusable functions. Run after schema.sql.

-- Is the vehicle free for the whole period?
CREATE OR REPLACE FUNCTION is_vehicle_available(p_vehicle_id INT, p_start TIMESTAMP, p_end TIMESTAMP)
RETURNS BOOLEAN LANGUAGE sql STABLE AS $$
    SELECT EXISTS (SELECT 1 FROM vehicles
                   WHERE vehicle_id = p_vehicle_id AND operational_status = 'ACTIVE')
       AND NOT EXISTS (
            SELECT 1
            FROM vehicle_allocations a
            LEFT JOIN reservations r     ON r.allocation_id = a.allocation_id
            LEFT JOIN rental_contracts c ON c.reservation_id = r.reservation_id
            WHERE a.vehicle_id = p_vehicle_id
              AND a.status = 'ACTIVE'
              AND a.start_time < p_end
              -- a late car that is still out stays blocked until now
              AND CASE WHEN c.status = 'ACTIVE' THEN GREATEST(a.end_time, LOCALTIMESTAMP)
                       ELSE a.end_time END > p_start
       );
$$;

-- Number of billed days (every started 24h counts, minimum 1)
CREATE OR REPLACE FUNCTION rental_duration_days(p_start TIMESTAMP, p_end TIMESTAMP)
RETURNS INT LANGUAGE sql IMMUTABLE AS $$
    SELECT GREATEST(1, CEIL(EXTRACT(EPOCH FROM (p_end - p_start)) / 86400.0))::INT;
$$;

-- Charge for km above the allowance (0 while the car is not returned)
CREATE OR REPLACE FUNCTION calc_extra_km_charge(p_contract_id INT)
RETURNS NUMERIC LANGUAGE sql STABLE AS $$
    SELECT GREATEST(0,
               COALESCE(c.return_mileage - c.pickup_mileage, 0)
               - r.agreed_km_per_day * GREATEST(
                     rental_duration_days(a.start_time, a.end_time),
                     rental_duration_days(c.actual_pickup, COALESCE(c.actual_return, LOCALTIMESTAMP)))
           ) * r.agreed_extra_km_rate
    FROM rental_contracts c
    JOIN reservations r        ON r.reservation_id = c.reservation_id
    JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
    WHERE c.contract_id = p_contract_id;
$$;

-- Late penalty: 1 hour of grace, then 150% of the daily rate for each started day
CREATE OR REPLACE FUNCTION calc_late_penalty(p_contract_id INT)
RETURNS NUMERIC LANGUAGE sql STABLE AS $$
    SELECT CASE
             WHEN COALESCE(c.actual_return, LOCALTIMESTAMP) <= a.end_time + INTERVAL '1 hour' THEN 0
             ELSE rental_duration_days(a.end_time, COALESCE(c.actual_return, LOCALTIMESTAMP))
                  * r.agreed_daily_rate * 1.5
           END
    FROM rental_contracts c
    JOIN reservations r        ON r.reservation_id = c.reservation_id
    JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
    WHERE c.contract_id = p_contract_id;
$$;

-- Booked days + extra km + late penalty + damages charged to the customer
CREATE OR REPLACE FUNCTION calc_total_rental_cost(p_contract_id INT)
RETURNS NUMERIC LANGUAGE sql STABLE AS $$
    SELECT ROUND(
             rental_duration_days(a.start_time, a.end_time) * r.agreed_daily_rate
             + calc_extra_km_charge(c.contract_id)
             + calc_late_penalty(c.contract_id)
             + COALESCE((SELECT SUM(d.customer_charge) FROM damage_reports d
                         WHERE d.contract_id = c.contract_id), 0)
           , 2)
    FROM rental_contracts c
    JOIN reservations r        ON r.reservation_id = c.reservation_id
    JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
    WHERE c.contract_id = p_contract_id;
$$;

-- Total cost minus successful payments (negative = we owe the customer)
CREATE OR REPLACE FUNCTION calc_remaining_balance(p_contract_id INT)
RETURNS NUMERIC LANGUAGE sql STABLE AS $$
    SELECT calc_total_rental_cost(p_contract_id)
           - COALESCE((SELECT SUM(amount) FROM payments
                       WHERE contract_id = p_contract_id AND status = 'PAID'), 0);
$$;
