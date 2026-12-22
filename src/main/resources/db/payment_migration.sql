-- Payment Flow & VNPay Sandbox Migration
-- Run this script on the `qr_ticket` MySQL database BEFORE starting Spring Boot
-- (required because spring.jpa.hibernate.ddl-auto=validate).

-- 1. Add expiration timestamp for PENDING bookings
ALTER TABLE bookings
    ADD COLUMN expires_at DATETIME NULL AFTER updated_at;

CREATE INDEX idx_bookings_status_expires_at
    ON bookings (status, expires_at);

-- 2. Create payments table for VNPay transaction history
CREATE TABLE IF NOT EXISTS payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    booking_id BIGINT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL,
    transaction_code VARCHAR(100) NOT NULL,
    gateway_transaction_no VARCHAR(100) NULL,
    gateway_response_code VARCHAR(20) NULL,
    failure_reason VARCHAR(255) NULL,
    paid_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_payments_transaction_code UNIQUE (transaction_code),
    CONSTRAINT fk_payments_booking FOREIGN KEY (booking_id) REFERENCES bookings (id)
);

CREATE INDEX idx_payments_booking_id
    ON payments (booking_id);
