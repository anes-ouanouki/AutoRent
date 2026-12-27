-- seed.sql : sample data. Run after schema.sql (before or after triggers.sql).
-- WARNING: erases all existing data.
-- Dates are relative to today, so "overdue", "upcoming", etc. always work.
BEGIN;

TRUNCATE damage_reports, maintenance, insurance_policies, payments, rental_contracts, reservations,
    vehicle_allocations, vehicles, models, categories, brands, users, employees,
    driving_licenses, customers RESTART IDENTITY CASCADE;

-- Historical data would be rejected by the business rules, so pause them
ALTER TABLE vehicle_allocations DISABLE TRIGGER USER;
ALTER TABLE reservations        DISABLE TRIGGER USER;
ALTER TABLE rental_contracts    DISABLE TRIGGER USER;
ALTER TABLE maintenance         DISABLE TRIGGER USER;

-- ===== Employees and users =====
INSERT INTO employees (first_name, last_name, phone, email, hire_date, is_active) VALUES
('Amine','Belkacem','0550100001','amine.b@rental.dz','2020-02-01',TRUE),   -- 1 admin
('Sara','Haddad','0550100002','sara.h@rental.dz','2021-03-15',TRUE),       -- 2 manager
('Yacine','Mansouri','0550100003','yacine.m@rental.dz','2022-01-10',TRUE), -- 3 agent
('Lina','Cherif','0550100004','lina.c@rental.dz','2023-06-01',TRUE),       -- 4 agent
('Karim','Bouzid','0550100005','karim.b@rental.dz','2021-09-20',TRUE),     -- 5 mechanic
('Nabil','Ferhat','0550100006','nabil.f@rental.dz','2022-11-05',TRUE),     -- 6 mechanic
('Imene','Saadi','0550100007','imene.s@rental.dz','2020-05-12',FALSE);     -- 7 left the company

-- Password of every user: password123 (BCrypt)
INSERT INTO users (employee_id, username, password_hash, role, is_active) VALUES
(1,'admin','$2a$10$Gqq6cKyrYNCBa9dOpb0BOeMnCBV0pF/7tsrPAMU0C5VyRqhF3yxqu','ADMIN',TRUE),
(2,'sara','$2a$10$Gqq6cKyrYNCBa9dOpb0BOeMnCBV0pF/7tsrPAMU0C5VyRqhF3yxqu','MANAGER',TRUE),
(3,'yacine','$2a$10$Gqq6cKyrYNCBa9dOpb0BOeMnCBV0pF/7tsrPAMU0C5VyRqhF3yxqu','AGENT',TRUE),
(4,'lina','$2a$10$Gqq6cKyrYNCBa9dOpb0BOeMnCBV0pF/7tsrPAMU0C5VyRqhF3yxqu','AGENT',TRUE),
(5,'karim','$2a$10$Gqq6cKyrYNCBa9dOpb0BOeMnCBV0pF/7tsrPAMU0C5VyRqhF3yxqu','MECHANIC',TRUE),
(7,'imene','$2a$10$Gqq6cKyrYNCBa9dOpb0BOeMnCBV0pF/7tsrPAMU0C5VyRqhF3yxqu','AGENT',FALSE);

-- ===== Customers and licenses =====
INSERT INTO customers (first_name, last_name, date_of_birth, national_id, phone, email, address, created_at)
SELECT f, l, DATE '1970-01-01' + n::int * 320, 'NID' || LPAD(n::text, 8, '0'),
       '0661' || LPAD(n::text, 6, '0'), LOWER(f) || '.' || LOWER(l) || n || '@mail.dz',
       city, LOCALTIMESTAMP - INTERVAL '2 years' + n * INTERVAL '5 days'
FROM (SELECT row_number() OVER () AS n, * FROM (VALUES
    ('Mohamed','Amrani','Alger'),('Fatima','Zerrouki','Oran'),('Ali','Benali','Constantine'),
    ('Nadia','Khelifi','Blida'),('Omar','Toumi','Setif'),('Amel','Rahmani','Annaba'),
    ('Sofiane','Meziane','Tizi Ouzou'),('Yasmine','Larbi','Alger'),('Rachid','Hamidi','Bejaia'),
    ('Samira','Boudiaf','Tlemcen'),('Walid','Slimani','Alger'),('Houda','Brahimi','Batna'),
    ('Mehdi','Ouali','Boumerdes'),('Karima','Djebbar','Alger'),('Farid','Nouri','Ghardaia'),
    ('Ines','Messaoudi','Oran'),('Bilal','Kaci','Bouira'),('Meriem','Sahraoui','Ouargla'),
    ('Hamza','Belaid','Alger'),('Salima','Guerfi','Skikda'),('Adel','Ziani','Medea'),
    ('Rym','Lounis','Alger'),('Tarek','Fellah','Biskra'),('Asma','Dahmani','Jijel'),
    ('Nassim','Aouadi','Chlef'),('Lamia','Bensalem','Alger'),('Reda','Hadjadj','Mostaganem'),
    ('Chahra','Mokrani','Tipaza'),('Ayoub','Seddiki','Relizane'),('Dalia','Benamar','Alger')
) AS t(f, l, city)) x;

-- 28 = blacklisted, 29 = inactive account
UPDATE customers SET blacklisted_at = LOCALTIMESTAMP - INTERVAL '20 days',
       blacklist_reason = 'Repeated unpaid rentals' WHERE customer_id = 28;
UPDATE customers SET is_active = FALSE WHERE customer_id = 29;

-- Customer 27 has an expired license, customer 30 has none
INSERT INTO driving_licenses (customer_id, license_number, issue_date, expiry_date)
SELECT customer_id, 'DL' || LPAD(customer_id::text, 6, '0'),
       CURRENT_DATE - 2000,
       CASE WHEN customer_id = 27 THEN CURRENT_DATE - 15 ELSE CURRENT_DATE + 1500 END
FROM customers WHERE customer_id <> 30;

-- Customer 1 also has an old, expired license
INSERT INTO driving_licenses (customer_id, license_number, issue_date, expiry_date) VALUES
(1, 'DL-OLD-0001', CURRENT_DATE - 5000, CURRENT_DATE - 2001);

-- ===== Fleet =====
INSERT INTO brands (name) VALUES
('Renault'),('Dacia'),('Peugeot'),('Volkswagen'),('Toyota'),('Hyundai'),('Kia'),('Mercedes-Benz');

INSERT INTO categories (name, description) VALUES
('Economy','Small city cars'),('Sedan','Comfortable four-door cars'),
('SUV','Higher cars for families and trips'),('Luxury','Premium vehicles'),('Van','Minibuses and utility');

INSERT INTO models (brand_id, category_id, name) VALUES
(1,1,'Clio'),(2,1,'Sandero'),(2,2,'Logan'),(3,1,'208'),(3,2,'301'),(4,2,'Passat'),
(5,3,'RAV4'),(6,3,'Tucson'),(7,3,'Sportage'),(8,4,'E-Class'),(1,5,'Trafic'),(7,1,'Picanto');

-- 26 vehicles: 25 = out of service, 26 = retired
INSERT INTO vehicles (model_id, registration_number, vin, production_year, color, mileage, transmission,
                      fuel_type, daily_rate, included_km_per_day, extra_km_rate, photo_path)
SELECT m,
       LPAD((10000 + n)::text, 5, '0') || '-1' || (19 + n % 6) || '-16',
       'VF1' || LPAD(n::text, 14, '0'),
       2019 + n % 6,
       (ARRAY['White','Black','Grey','Red','Blue'])[1 + n % 5],
       60000 + n * 1500,
       CASE WHEN n % 3 = 0 THEN 'AUTOMATIC' ELSE 'MANUAL' END,
       CASE WHEN n % 7 = 0 THEN 'HYBRID' WHEN n % 2 = 0 THEN 'DIESEL' ELSE 'PETROL' END,
       (ARRAY[4500,4000,5000,5000,6000,9000,12000,11000,11000,20000,10000,3500])[m],
       250, 25,
       'photos/vehicle_' || n || '.jpg'
FROM (SELECT n, 1 + (n - 1) % 12 AS m FROM generate_series(1, 26) n) x;

UPDATE vehicles SET operational_status = 'OUT_OF_SERVICE' WHERE vehicle_id = 25;
UPDATE vehicles SET operational_status = 'RETIRED' WHERE vehicle_id = 26;

-- Insurance: an old policy for everyone, then the current one
INSERT INTO insurance_policies (vehicle_id, provider, policy_number, start_date, expiry_date)
SELECT vehicle_id, 'SAA', 'OLD-' || vehicle_id, CURRENT_DATE - 700, CURRENT_DATE - 336
FROM vehicles;

INSERT INTO insurance_policies (vehicle_id, provider, policy_number, start_date, expiry_date)
SELECT vehicle_id,
       (ARRAY['SAA','CAAT','CAAR','Alliance'])[1 + vehicle_id % 4],
       'POL-' || vehicle_id,
       CURRENT_DATE - 335,
       CASE WHEN vehicle_id = 25 THEN CURRENT_DATE - 10          -- expired
            WHEN vehicle_id IN (3, 9, 14) THEN CURRENT_DATE + vehicle_id  -- expiring soon
            ELSE CURRENT_DATE + 100 + vehicle_id END
FROM vehicles WHERE vehicle_id <> 26;

-- ===== Rental history =====
-- 24 vehicles x 12 past rentals (the more popular vehicles get more)
INSERT INTO vehicle_allocations (vehicle_id, start_time, end_time, allocation_type, status)
SELECT v, s, s + (1 + (v + k) % 6) * INTERVAL '1 day', 'RESERVATION', 'COMPLETED'
FROM (SELECT v, k, CURRENT_DATE - (k * 28) - (v % 5) + TIME '09:00' AS s
      FROM generate_series(1, 24) v, generate_series(1, 12) k
      WHERE v <= 8 OR k % 3 <> 0) x
ORDER BY s, v;

-- Customers 1 to 25 take turns
INSERT INTO reservations (allocation_id, customer_id, employee_id, created_at,
                          agreed_daily_rate, agreed_km_per_day, agreed_extra_km_rate)
SELECT a.allocation_id, 1 + a.allocation_id % 25, 3 + a.allocation_id % 2,
       a.start_time - INTERVAL '3 days', v.daily_rate, v.included_km_per_day, v.extra_km_rate
FROM vehicle_allocations a JOIN vehicles v ON v.vehicle_id = a.vehicle_id
ORDER BY a.allocation_id;

-- Some returns are late, some drive more than allowed
INSERT INTO rental_contracts (reservation_id, license_id, pickup_employee_id, return_employee_id,
                              actual_pickup, actual_return, pickup_mileage, return_mileage, status)
SELECT r.reservation_id, r.customer_id, r.employee_id, 3 + r.reservation_id % 2,
       a.start_time,
       a.end_time + CASE WHEN r.reservation_id % 17 = 0 THEN INTERVAL '26 hours'
                         ELSE INTERVAL '0' END,
       m.km,
       m.km + rental_duration_days(a.start_time, a.end_time)
              * CASE WHEN r.reservation_id % 11 = 0 THEN 320 ELSE 180 END,
       'COMPLETED'
FROM reservations r
JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
JOIN vehicles v            ON v.vehicle_id = a.vehicle_id
-- older rentals have lower mileage
CROSS JOIN LATERAL (SELECT v.mileage - ((CURRENT_DATE - a.start_time::date) * 100) AS km) m
ORDER BY r.reservation_id;

-- Damages on a few past rentals
INSERT INTO damage_reports (contract_id, employee_id, description, repair_cost, customer_charge, reported_at)
SELECT contract_id, return_employee_id,
       CASE WHEN contract_id % 2 = 0 THEN 'Scratched rear bumper' ELSE 'Broken side mirror' END,
       15000, CASE WHEN contract_id % 58 = 0 THEN 0 ELSE 10000 END, actual_return
FROM rental_contracts WHERE contract_id % 29 = 0;

-- ===== Current situations =====
CREATE TEMP TABLE current_cases (
    vehicle_id INT, customer_id INT, start_day INT, end_day INT,
    picked_up BOOLEAN, cancelled BOOLEAN, label TEXT
) ON COMMIT DROP;

INSERT INTO current_cases VALUES
( 1,  2, -2,  3, TRUE,  FALSE, 'active'),
( 2,  3, -1,  4, TRUE,  FALSE, 'active'),
( 4,  4, -8, -3, TRUE,  FALSE, 'overdue'),
( 5,  5, -5, -1, TRUE,  FALSE, 'overdue'),
( 6,  6,  0,  3, FALSE, FALSE, 'pickup today'),
( 7,  7,  5,  9, FALSE, FALSE, 'upcoming'),
( 8,  8, 12, 20, FALSE, FALSE, 'upcoming'),
(10,  9,  4,  8, FALSE, TRUE,  'cancelled'),
(11, 10,-12,-10, FALSE, FALSE, 'no show');

-- Times are whole days from midnight today
INSERT INTO vehicle_allocations (vehicle_id, start_time, end_time, allocation_type, status)
SELECT vehicle_id, CURRENT_DATE + start_day, CURRENT_DATE + end_day, 'RESERVATION',
       CASE WHEN cancelled THEN 'CANCELLED' WHEN label = 'no show' THEN 'COMPLETED' ELSE 'ACTIVE' END
FROM current_cases;

INSERT INTO reservations (allocation_id, customer_id, employee_id, created_at,
                          agreed_daily_rate, agreed_km_per_day, agreed_extra_km_rate, cancelled_at)
SELECT a.allocation_id, c.customer_id, 3, LEAST(a.start_time, LOCALTIMESTAMP) - INTERVAL '2 days',
       v.daily_rate, v.included_km_per_day, v.extra_km_rate,
       CASE WHEN c.cancelled THEN LOCALTIMESTAMP - INTERVAL '1 day' END
FROM current_cases c
JOIN vehicle_allocations a ON a.vehicle_id = c.vehicle_id
     AND a.start_time = CURRENT_DATE + c.start_day AND a.end_time = CURRENT_DATE + c.end_day
JOIN vehicles v ON v.vehicle_id = c.vehicle_id;

INSERT INTO rental_contracts (reservation_id, license_id, pickup_employee_id, actual_pickup, pickup_mileage)
SELECT r.reservation_id, r.customer_id, 4, a.start_time, v.mileage
FROM current_cases c
JOIN vehicle_allocations a ON a.vehicle_id = c.vehicle_id
     AND a.start_time = CURRENT_DATE + c.start_day AND a.end_time = CURRENT_DATE + c.end_day
JOIN reservations r ON r.allocation_id = a.allocation_id
JOIN vehicles v     ON v.vehicle_id = c.vehicle_id
WHERE c.picked_up
ORDER BY r.reservation_id;

-- ===== Payments =====
-- Completed rentals: paid in full, except a few special ones
INSERT INTO payments (contract_id, amount, payment_method, payment_date, status)
SELECT contract_id,
       CASE WHEN contract_id % 23 = 0 THEN ROUND(calc_total_rental_cost(contract_id) / 2, 2)  -- partial
            ELSE calc_total_rental_cost(contract_id) END,
       (ARRAY['CASH','CARD','BANK_TRANSFER','CHEQUE'])[1 + contract_id % 4],
       actual_return,
       CASE WHEN contract_id % 41 = 0 THEN 'FAILED'
            WHEN contract_id % 47 = 0 THEN 'PENDING'
            ELSE 'PAID' END
FROM rental_contracts WHERE status = 'COMPLETED';

-- One payment made by mistake, then refunded
INSERT INTO payments (contract_id, amount, payment_method, payment_date, status) VALUES
(1, 5000, 'CARD', LOCALTIMESTAMP - INTERVAL '300 days', 'REFUNDED');

-- Active rentals: half paid as a deposit
INSERT INTO payments (contract_id, amount, payment_method, payment_date, status)
SELECT rc.contract_id, r.agreed_daily_rate * rental_duration_days(a.start_time, a.end_time) / 2,
       'CASH', rc.actual_pickup, 'PAID'
FROM rental_contracts rc
JOIN reservations r        ON r.reservation_id = rc.reservation_id
JOIN vehicle_allocations a ON a.allocation_id = r.allocation_id
WHERE rc.status = 'ACTIVE';

-- ===== Maintenance =====
CREATE TEMP TABLE maint_cases (
    vehicle_id INT, start_day INT, end_day INT, type TEXT, cost NUMERIC, done BOOLEAN
) ON COMMIT DROP;

INSERT INTO maint_cases VALUES
( 1, -345, -344, 'OIL_CHANGE',  6500, TRUE),
( 2, -345, -343, 'TIRES',      42000, TRUE),
( 3, -346, -344, 'INSPECTION',  4000, TRUE),
( 7, -347, -344, 'REPAIR',     85000, TRUE),
(13, -348, -347, 'CLEANING',    2000, TRUE),
( 9,   -1,    2, 'REPAIR',     30000, FALSE),  -- in the workshop now
(12,    0,    1, 'OIL_CHANGE',  6500, FALSE),
(15,   15,   16, 'INSPECTION',  4000, FALSE),  -- planned
(25,   -5,   25, 'REPAIR',    120000, FALSE);

INSERT INTO vehicle_allocations (vehicle_id, start_time, end_time, allocation_type, status)
SELECT vehicle_id, CURRENT_DATE + start_day, CURRENT_DATE + end_day, 'MAINTENANCE',
       CASE WHEN done THEN 'COMPLETED' ELSE 'ACTIVE' END
FROM maint_cases;

INSERT INTO maintenance (allocation_id, mechanic_id, maintenance_type, description, cost, completed_at)
SELECT a.allocation_id, 5 + m.vehicle_id % 2, m.type, 'Sample ' || LOWER(m.type), m.cost,
       CASE WHEN m.done THEN a.end_time END
FROM maint_cases m
JOIN vehicle_allocations a ON a.vehicle_id = m.vehicle_id AND a.allocation_type = 'MAINTENANCE'
     AND a.start_time = CURRENT_DATE + m.start_day;

ALTER TABLE vehicle_allocations ENABLE TRIGGER USER;
ALTER TABLE reservations        ENABLE TRIGGER USER;
ALTER TABLE rental_contracts    ENABLE TRIGGER USER;
ALTER TABLE maintenance         ENABLE TRIGGER USER;

COMMIT;
