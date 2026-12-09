-- Optional sample data for a newly initialized local demonstration database.
-- All three demo web accounts use ResortDemo8.
INSERT INTO customer(name,email,password_hash) VALUES
 ('Demo Customer','customer@example.test','$2a$10$k13lEcYqemXLEk4oOpA4SesUQYS5.shjEy4hCB6HoRXYJs9yhmAFy'),
 ('Demo Member','member@example.test','$2a$10$k13lEcYqemXLEk4oOpA4SesUQYS5.shjEy4hCB6HoRXYJs9yhmAFy');
INSERT INTO staff_account(email,password_hash) VALUES
 ('staff@example.test','$2a$10$k13lEcYqemXLEk4oOpA4SesUQYS5.shjEy4hCB6HoRXYJs9yhmAFy');
INSERT INTO room(room_number,room_type,nightly_rate,capacity,facilities,status) VALUES
 ('101','STANDARD',280.00,1,'Wi-Fi, single bed and private bathroom','AVAILABLE'),
 ('201','DELUXE',420.00,4,'Wi-Fi, two bedrooms, living room, dining room and kitchenette','AVAILABLE'),
 ('301','FAMILY',640.00,2,'Wi-Fi, two single beds and private bathroom','AVAILABLE'),
 ('202','DELUXE',420.00,4,'Wi-Fi, two bedrooms, living room, dining room and kitchenette','UNDER_MAINTENANCE');
SET @member := (SELECT customer_id FROM customer WHERE email='member@example.test');
START TRANSACTION;
INSERT INTO membership(customer_id,active,start_date) VALUES(@member,TRUE,DATE(UTC_TIMESTAMP() + INTERVAL 8 HOUR));
INSERT INTO membership_payment_record(membership_id,amount,method,paid_at)
VALUES(LAST_INSERT_ID(),99.00,'Alipay',UTC_TIMESTAMP(6));
COMMIT;


-- Features aligned with the room overview for newly seeded databases.
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'BREAKFAST' FROM room WHERE room_number IN ('201','301','202');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'TOILETRY_KIT' FROM room WHERE room_number IN ('101','301');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'BOTTLED_BODY_WASH' FROM room WHERE room_number IN ('201','202');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'NO_COOKING' FROM room WHERE room_number IN ('101','301');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'SIMPLE_MEALS' FROM room WHERE room_number IN ('201','202');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'COOKING_ALLOWED' FROM room WHERE room_number IN ('201','202');

INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'NO_PETS' FROM room WHERE room_number IN ('101','201','301','202');
INSERT IGNORE INTO room_amenity(room_id,amenity_code) SELECT room_id,'SMOKING_ALLOWED' FROM room WHERE room_number IN ('101','201','301','202');

UPDATE room SET inventory_total=3 WHERE room_number IN ('101','201','301','202');
