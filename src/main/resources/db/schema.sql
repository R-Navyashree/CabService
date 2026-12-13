-- LnT RideDesk — database schema
-- Uses IF NOT EXISTS / ADD COLUMN IF NOT EXISTS so re-running never destroys existing data.

-- ----------------------------
-- Drivers
-- ----------------------------
CREATE TABLE IF NOT EXISTS drivers (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100)    NOT NULL,
    phone           VARCHAR(15)     NOT NULL UNIQUE,
    licence_expiry  DATE            NOT NULL,
    active          BOOLEAN         NOT NULL DEFAULT TRUE
);

-- ----------------------------
-- Vehicles
-- ----------------------------
CREATE TABLE IF NOT EXISTS vehicles (
    id                BIGINT          AUTO_INCREMENT PRIMARY KEY,
    number            VARCHAR(20)     NOT NULL UNIQUE,  -- e.g. KA-01-AB-1234
    model             VARCHAR(100)    NOT NULL,
    car_type          VARCHAR(50)     NOT NULL,         -- SEDAN, SUV, etc.
    insurance_expiry  DATE            NOT NULL,
    active            BOOLEAN         NOT NULL DEFAULT TRUE
);

-- ----------------------------
-- Users (owner login)
-- ----------------------------
CREATE TABLE IF NOT EXISTS users (
    id             BIGINT          AUTO_INCREMENT PRIMARY KEY,
    username       VARCHAR(50)     NOT NULL UNIQUE,
    password_hash  VARCHAR(255)    NOT NULL,            -- BCrypt hash, never plain text
    role           VARCHAR(20)     NOT NULL DEFAULT 'OWNER'
);

-- ----------------------------
-- Bookings
-- ----------------------------
CREATE TABLE IF NOT EXISTS bookings (
    id                BIGINT          AUTO_INCREMENT PRIMARY KEY,
    reference         VARCHAR(20)     NOT NULL UNIQUE,   -- e.g. RD-20261210-0001
    customer_name     VARCHAR(100)    NOT NULL,
    phone             VARCHAR(15)     NOT NULL,
    trip_type         VARCHAR(30)     NOT NULL,          -- AIRPORT, LOCAL, ONE_WAY, OUTSTATION
    pickup            VARCHAR(255)    NOT NULL,
    drop_location     VARCHAR(255)    NOT NULL,
    pickup_time       DATETIME        NOT NULL,
    expected_end_time DATETIME        NULL,              -- set when driver is assigned
    car_type          VARCHAR(50)     NOT NULL,
    source            VARCHAR(20)     NOT NULL DEFAULT 'WEBSITE',  -- WEBSITE, CALL, WHATSAPP
    status            VARCHAR(20)     NOT NULL DEFAULT 'REQUESTED',
    -- Status values: REQUESTED, ACCEPTED, REJECTED, ASSIGNED, COMPLETED, CANCELLED
    driver_id         BIGINT          NULL,
    vehicle_id        BIGINT          NULL,
    created_at        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_booking_driver  FOREIGN KEY (driver_id)  REFERENCES drivers(id),
    CONSTRAINT fk_booking_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id)
);

-- Phase 7: add fare columns to bookings (safe — IF NOT EXISTS skips if already present)
ALTER TABLE bookings
    ADD COLUMN IF NOT EXISTS distance_km    DECIMAL(8,2)  NULL COMMENT 'km entered by owner at assignment',
    ADD COLUMN IF NOT EXISTS suggested_fare DECIMAL(10,2) NULL COMMENT 'calculated from rates table',
    ADD COLUMN IF NOT EXISTS agreed_fare    DECIMAL(10,2) NULL COMMENT 'final fare agreed with customer';

-- ----------------------------
-- Rates (Phase 7)
-- ----------------------------
CREATE TABLE IF NOT EXISTS rates (
    id          BIGINT        AUTO_INCREMENT PRIMARY KEY,
    car_type    VARCHAR(50)   NOT NULL,
    trip_type   VARCHAR(30)   NOT NULL,
    base_fare   DECIMAL(10,2) NOT NULL COMMENT 'fixed charge regardless of distance',
    per_km_rate DECIMAL(10,2) NOT NULL COMMENT 'charge per kilometre',
    min_fare    DECIMAL(10,2) NOT NULL COMMENT 'floor — fare never goes below this',
    UNIQUE KEY uq_rate (car_type, trip_type)
    -- upsert via INSERT ... ON DUPLICATE KEY UPDATE so edits are safe
);
