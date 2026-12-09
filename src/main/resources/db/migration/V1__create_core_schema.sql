CREATE TABLE customer (
 customer_id BIGINT AUTO_INCREMENT PRIMARY KEY,
 name VARCHAR(100) NOT NULL,
 email VARCHAR(254) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL
) ENGINE=InnoDB;
CREATE TABLE staff_account (
 staff_id BIGINT AUTO_INCREMENT PRIMARY KEY,
 email VARCHAR(254) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL
) ENGINE=InnoDB;
CREATE TABLE room (
 room_id BIGINT AUTO_INCREMENT PRIMARY KEY,
 room_number VARCHAR(30) NOT NULL UNIQUE,
 room_type VARCHAR(20) COLLATE utf8mb4_0900_bin NOT NULL CHECK(room_type IN ('STANDARD','DELUXE','FAMILY')),
 nightly_rate DECIMAL(12,2) NOT NULL CHECK(nightly_rate >= 0),
 capacity INT NOT NULL CHECK(capacity > 0),
 facilities TEXT NOT NULL,
 status VARCHAR(25) COLLATE utf8mb4_0900_bin NOT NULL CHECK(status IN ('AVAILABLE','UNAVAILABLE','UNDER_MAINTENANCE')),
 deleted BOOLEAN NOT NULL DEFAULT FALSE CHECK(deleted IN (0,1)),
 INDEX room_catalogue(deleted,status,room_type,capacity)
) ENGINE=InnoDB;
CREATE TABLE booking (
 booking_id INT AUTO_INCREMENT PRIMARY KEY,
 customer_id BIGINT NOT NULL,
 FOREIGN KEY (customer_id) REFERENCES customer(customer_id),
 room_id BIGINT NOT NULL,
 FOREIGN KEY (room_id) REFERENCES room(room_id),
 check_in DATE NOT NULL,
 check_out DATE NOT NULL,
 guest_name VARCHAR(100) NOT NULL,
 guest_count INT NOT NULL CHECK(guest_count > 0),
 contact_email VARCHAR(254) NOT NULL,
 quoted_total DECIMAL(12,2) NOT NULL CHECK(quoted_total >= 0),
 hold_until DATETIME(6) NOT NULL,
 status VARCHAR(20) COLLATE utf8mb4_0900_bin NOT NULL CHECK(status IN ('PENDING_PAYMENT','CONFIRMED','EXPIRED','COMPLETED')),
 room_number_snapshot VARCHAR(30) NOT NULL,
 room_type_snapshot VARCHAR(20) COLLATE utf8mb4_0900_bin NOT NULL CHECK(room_type_snapshot IN ('STANDARD','DELUXE','FAMILY')),
 rate_snapshot DECIMAL(12,2) NOT NULL CHECK(rate_snapshot >= 0),
 CHECK(DATEDIFF(check_out,check_in) BETWEEN 1 AND 30),
 INDEX booking_overlap(room_id,status,check_in,check_out),
 INDEX booking_history(customer_id,booking_id),
 INDEX booking_expiry(status,hold_until),
 INDEX booking_arrivals(status,check_in)
) ENGINE=InnoDB;
CREATE TABLE payment (
 payment_id INT PRIMARY KEY,
 booking_id INT NOT NULL UNIQUE,
 FOREIGN KEY (booking_id) REFERENCES booking(booking_id),
 amount DECIMAL(12,2) NOT NULL CHECK(amount >= 0),
 method VARCHAR(10) COLLATE utf8mb4_0900_bin NOT NULL CHECK(method IN ('Alipay','Wechat')),
 paid_at DATETIME(6) NOT NULL,
 CHECK(payment_id = booking_id)
) ENGINE=InnoDB;
CREATE TABLE membership (
 membership_id BIGINT AUTO_INCREMENT PRIMARY KEY,
 customer_id BIGINT NOT NULL UNIQUE,
 FOREIGN KEY (customer_id) REFERENCES customer(customer_id),
 active BOOLEAN NOT NULL CHECK(active IN (0,1)),
 start_date DATE NOT NULL
) ENGINE=InnoDB;
CREATE TABLE membership_payment_record (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 membership_id BIGINT NOT NULL UNIQUE,
 FOREIGN KEY (membership_id) REFERENCES membership(membership_id),
 amount DECIMAL(12,2) NOT NULL CHECK(amount = 99.00),
 method VARCHAR(10) COLLATE utf8mb4_0900_bin NOT NULL CHECK(method IN ('Alipay','Wechat')),
 paid_at DATETIME(6) NOT NULL
) ENGINE=InnoDB;
CREATE TABLE special_request (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 booking_id INT NOT NULL UNIQUE,
 FOREIGN KEY (booking_id) REFERENCES booking(booking_id),
 text VARCHAR(500) NOT NULL CHECK(CHAR_LENGTH(TRIM(text)) > 0),
 status VARCHAR(30) COLLATE utf8mb4_0900_bin NOT NULL CHECK(status IN ('PENDING','ACKNOWLEDGED','UNABLE_TO_ACCOMMODATE'))
) ENGINE=InnoDB;
CREATE TABLE reminder_log (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 booking_id INT NOT NULL UNIQUE,
 FOREIGN KEY (booking_id) REFERENCES booking(booking_id),
 state VARCHAR(20) COLLATE utf8mb4_0900_bin NOT NULL CHECK(state IN ('READY','SENDING','RETRY_WAIT','SENT','FAILED')),
 attempt_count INT NOT NULL CHECK(attempt_count BETWEEN 0 AND 4),
 next_attempt_at DATETIME(6),
 lease_until DATETIME(6),
 lease_token VARCHAR(36),
 last_error VARCHAR(500),
 sent_at DATETIME(6),
 INDEX reminder_retry(state,next_attempt_at),
 INDEX reminder_lease(state,lease_until)
) ENGINE=InnoDB;

