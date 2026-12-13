-- LnT RideDesk — database schema
-- CREATE TABLE IF NOT EXISTS means re-running never destroys existing data.
-- New columns for existing databases are added via ALTER TABLE (see README migration section).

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
    number            VARCHAR(20)     NOT NULL UNIQUE,
    model             VARCHAR(100)    NOT NULL,
    car_type          VARCHAR(50)     NOT NULL,
    insurance_expiry  DATE            NOT NULL,
    active            BOOLEAN         NOT NULL DEFAULT TRUE
);

-- ----------------------------
-- Users (owner login)
-- ----------------------------
CREATE TABLE IF NOT EXISTS users (
    id             BIGINT          AUTO_INCREMENT PRIMARY KEY,
    username       VARCHAR(50)     NOT NULL UNIQUE,
    password_hash  VARCHAR(255)    NOT NULL,
    role           VARCHAR(20)     NOT NULL DEFAULT 'OWNER'
);

-- ----------------------------
-- Bookings
-- ----------------------------
CREATE TABLE IF NOT EXISTS bookings (
    id                  BIGINT          AUTO_INCREMENT PRIMARY KEY,
    reference           VARCHAR(20)     NOT NULL UNIQUE,
    customer_name       VARCHAR(100)    NOT NULL,
    phone               VARCHAR(15)     NOT NULL,
    trip_type           VARCHAR(30)     NOT NULL,
    -- Packages: 4HR, 8HR, SHORT_DROP, OUTSTATION, LOCAL, AIRPORT_TRANSFER
    pickup              VARCHAR(255)    NOT NULL,
    drop_location       VARCHAR(255)    NOT NULL,
    pickup_time         DATETIME        NOT NULL,
    expected_end_time   DATETIME        NULL,
    car_type            VARCHAR(50)     NOT NULL,
    source              VARCHAR(20)     NOT NULL DEFAULT 'WEBSITE',
    -- source: WEBSITE, CALL, WHATSAPP
    status              VARCHAR(20)     NOT NULL DEFAULT 'REQUESTED',
    -- status: REQUESTED, ACCEPTED, REJECTED, ASSIGNED, COMPLETED, CANCELLED
    driver_id           BIGINT          NULL,
    vehicle_id          BIGINT          NULL,
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Phase 7a: fare columns
    distance_km         DECIMAL(8,2)    NULL,
    suggested_fare      DECIMAL(10,2)   NULL,
    agreed_fare         DECIMAL(10,2)   NULL,

    -- Phase 7b: payout columns (all DECIMAL — no floating point)
    driver_payout       DECIMAL(10,2)   NULL,
    outstation_bata     DECIMAL(10,2)   NULL,
    toll_parking_note   VARCHAR(255)    NULL,

    CONSTRAINT fk_booking_driver  FOREIGN KEY (driver_id)  REFERENCES drivers(id),
    CONSTRAINT fk_booking_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id)
);

-- ----------------------------
-- Rates (Phase 7a)
-- ----------------------------
CREATE TABLE IF NOT EXISTS rates (
    id          BIGINT        AUTO_INCREMENT PRIMARY KEY,
    car_type    VARCHAR(50)   NOT NULL,
    trip_type   VARCHAR(30)   NOT NULL,
    base_fare   DECIMAL(10,2) NOT NULL,
    per_km_rate DECIMAL(10,2) NOT NULL,
    min_fare    DECIMAL(10,2) NOT NULL,
    UNIQUE KEY uq_rate (car_type, trip_type)
);
