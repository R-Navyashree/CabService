-- LnT RideDesk — database schema
-- Uses IF NOT EXISTS so re-running on startup never destroys existing data.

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
    id               BIGINT          AUTO_INCREMENT PRIMARY KEY,
    reference        VARCHAR(20)     NOT NULL UNIQUE,   -- e.g. RD-20261210-0001
    customer_name    VARCHAR(100)    NOT NULL,
    phone            VARCHAR(15)     NOT NULL,
    trip_type        VARCHAR(30)     NOT NULL,          -- AIRPORT, LOCAL, ONE_WAY, OUTSTATION
    pickup           VARCHAR(255)    NOT NULL,
    drop_location    VARCHAR(255)    NOT NULL,
    pickup_time      DATETIME        NOT NULL,
    expected_end_time DATETIME       NULL,              -- set when driver is assigned
    car_type         VARCHAR(50)     NOT NULL,
    source           VARCHAR(20)     NOT NULL DEFAULT 'WEBSITE',  -- WEBSITE, CALL, WHATSAPP
    status           VARCHAR(20)     NOT NULL DEFAULT 'REQUESTED',
    -- Status values: REQUESTED, ACCEPTED, REJECTED, ASSIGNED, COMPLETED, CANCELLED
    driver_id        BIGINT          NULL,
    vehicle_id       BIGINT          NULL,
    created_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_booking_driver  FOREIGN KEY (driver_id)  REFERENCES drivers(id),
    CONSTRAINT fk_booking_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id)
);
