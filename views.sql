-- views.sql : run after functions.sql.

CREATE OR REPLACE VIEW v_vehicle_details AS
SELECT v.vehicle_id, b.name AS brand, m.name AS model, c.name AS category,
       v.registration_number, v.vin, v.production_year, v.color, v.mileage,
       v.transmission, v.fuel_type, v.daily_rate, v.included_km_per_day,
       v.extra_km_rate, v.operational_status, v.photo_path
FROM vehicles v
JOIN models m     ON m.model_id = v.model_id
JOIN brands b     ON b.brand_id = m.brand_id
JOIN categories c ON c.category_id = m.category_id;

CREATE OR REPLACE VIEW v_active_rentals AS
SELECT rc.contract_id, r.reservation_id,
       cu.customer_id, cu.first_name || ' ' || cu.last_name AS customer_name, cu.phone,
       v.vehicle_id, v.registration_number,
       rc.actual_pickup, a.end_time AS expected_return, rc.pickup_mileage,
       r.agreed_daily_rate,
       a.end_time < LOCALTIMESTAMP AS is_overdue
FROM rental_contracts rc
JOIN reservations r        ON r.reservation_id = rc.reservation_id
JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
JOIN customers cu          ON cu.customer_id = r.customer_id
JOIN vehicles v            ON v.vehicle_id = a.vehicle_id
WHERE rc.status = 'ACTIVE';

CREATE OR REPLACE VIEW v_vehicle_current_status AS
SELECT d.vehicle_id, d.brand, d.model, d.category, d.registration_number,
       CASE
           WHEN d.operational_status = 'RETIRED'        THEN 'RETIRED'
           WHEN d.operational_status = 'OUT_OF_SERVICE' THEN 'OUT_OF_SERVICE'
           WHEN EXISTS (SELECT 1 FROM v_active_rentals ar
                        WHERE ar.vehicle_id = d.vehicle_id) THEN 'RENTED'
           WHEN EXISTS (SELECT 1 FROM vehicle_allocations a
                        WHERE a.vehicle_id = d.vehicle_id AND a.status = 'ACTIVE'
                          AND a.allocation_type = 'MAINTENANCE'
                          AND a.start_time <= LOCALTIMESTAMP) THEN 'UNDER_MAINTENANCE'
           -- reserved = a pickup is expected today or is pending
           WHEN EXISTS (SELECT 1 FROM vehicle_allocations a
                        WHERE a.vehicle_id = d.vehicle_id AND a.status = 'ACTIVE'
                          AND a.allocation_type = 'RESERVATION'
                          AND a.start_time::date <= CURRENT_DATE
                          AND a.end_time > LOCALTIMESTAMP) THEN 'RESERVED'
           ELSE 'AVAILABLE'
       END AS current_status
FROM v_vehicle_details d;

CREATE OR REPLACE VIEW v_customer_rental_history AS
SELECT cu.customer_id, cu.first_name || ' ' || cu.last_name AS customer_name,
       r.reservation_id, rc.contract_id,
       v.vehicle_id, v.registration_number,
       a.start_time, a.end_time, rc.actual_pickup, rc.actual_return,
       CASE
           WHEN r.cancelled_at IS NOT NULL   THEN 'CANCELLED'
           WHEN rc.status IS NOT NULL        THEN rc.status      -- ACTIVE or COMPLETED
           WHEN a.end_time < LOCALTIMESTAMP  THEN 'NO_SHOW'
           ELSE 'UPCOMING'
       END AS rental_status,
       calc_total_rental_cost(rc.contract_id) AS total_cost  -- NULL if never picked up
FROM customers cu
JOIN reservations r             ON r.customer_id = cu.customer_id
JOIN vehicle_allocations a      ON a.allocation_id = r.allocation_id
JOIN vehicles v                 ON v.vehicle_id = a.vehicle_id
LEFT JOIN rental_contracts rc   ON rc.reservation_id = r.reservation_id;

CREATE OR REPLACE VIEW v_customer_balances AS
SELECT cu.customer_id, cu.first_name || ' ' || cu.last_name AS customer_name, cu.phone,
       COALESCE(SUM(calc_total_rental_cost(rc.contract_id)), 0) AS total_charged,
       COALESCE(SUM(calc_total_rental_cost(rc.contract_id)
                    - calc_remaining_balance(rc.contract_id)), 0) AS total_paid,
       COALESCE(SUM(calc_remaining_balance(rc.contract_id)), 0) AS balance
FROM customers cu
LEFT JOIN reservations r      ON r.customer_id = cu.customer_id
LEFT JOIN rental_contracts rc ON rc.reservation_id = r.reservation_id
GROUP BY cu.customer_id;

-- Latest policy of each vehicle, if expired or expiring within 30 days
CREATE OR REPLACE VIEW v_expiring_insurance AS
SELECT i.insurance_id, v.vehicle_id, v.registration_number, m.name AS model,
       i.provider, i.policy_number, i.expiry_date,
       i.expiry_date - CURRENT_DATE AS days_left          -- negative = expired
FROM (SELECT DISTINCT ON (vehicle_id) * FROM insurance_policies
      ORDER BY vehicle_id, expiry_date DESC) i
JOIN vehicles v ON v.vehicle_id = i.vehicle_id
JOIN models m   ON m.model_id = v.model_id
WHERE i.expiry_date <= CURRENT_DATE + 30
  AND v.operational_status <> 'RETIRED';
