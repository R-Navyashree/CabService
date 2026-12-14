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
    -- status: REQUESTED, ACCEPTED, POSTED, REJECTED, ASSIGNED, COMPLETED, CANCELLED
    driver_id           BIGINT          NULL,
    vehicle_id          BIGINT          NULL,
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Phase 9: assignment details captured per trip; legacy driver/vehicle IDs remain untouched.
    assigned_driver_name    VARCHAR(100) NULL,
    assigned_driver_phone   VARCHAR(15)  NULL,
    assigned_vehicle_number VARCHAR(20)  NULL,
    assigned_vehicle_model  VARCHAR(100) NULL,

    -- Phase 7a: fare columns
    distance_km         DECIMAL(8,2)    NULL,
    suggested_fare      DECIMAL(10,2)   NULL,
    agreed_fare         DECIMAL(10,2)   NULL,

    -- Phase 7b: payout columns (all DECIMAL — no floating point)
    driver_payout       DECIMAL(10,2)   NULL,
    outstation_bata     DECIMAL(10,2)   NULL,
    toll_parking_note   VARCHAR(255)    NULL,

    -- Phase 10 completion inputs. Existing completed rows keep NULL until completed through the new flow.
    actual_end_time         DATETIME        NULL,
    extra_customer_charge   DECIMAL(10,2)   NULL,
    extra_driver_pay        DECIMAL(10,2)   NULL,
    toll_amount             DECIMAL(10,2)   NULL,
    parking_amount          DECIMAL(10,2)   NULL,
    outstation_bata_days    INT             NULL,

    CONSTRAINT fk_booking_driver  FOREIGN KEY (driver_id)  REFERENCES drivers(id),
    CONSTRAINT fk_booking_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id)
);

-- ----------------------------
-- Customer payment ledger (Phase 11)
-- Entries are append-only; corrections link to the entry they reverse.
-- ----------------------------
CREATE TABLE IF NOT EXISTS booking_payments (
    id                       BIGINT          AUTO_INCREMENT PRIMARY KEY,
    booking_id               BIGINT          NOT NULL,
    payment_type             VARCHAR(10)     NOT NULL,
    amount                   DECIMAL(10,2)   NOT NULL,
    method                   VARCHAR(10)     NOT NULL,
    payment_date             DATE            NOT NULL,
    note                     VARCHAR(255)    NULL,
    reversal_of_payment_id   BIGINT          NULL,
    reason                   VARCHAR(255)    NULL,
    created_at               DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_booking_payment_id_booking (id, booking_id),
    UNIQUE KEY uq_booking_payment_reversal (reversal_of_payment_id),
    KEY idx_booking_payments_booking (booking_id, id),
    CONSTRAINT fk_booking_payment_booking
        FOREIGN KEY (booking_id) REFERENCES bookings(id),
    CONSTRAINT fk_booking_payment_reversal
        FOREIGN KEY (reversal_of_payment_id, booking_id)
        REFERENCES booking_payments(id, booking_id),
    CONSTRAINT chk_booking_payment_type
        CHECK (payment_type IN ('ADVANCE', 'BALANCE', 'REFUND')),
    CONSTRAINT chk_booking_payment_method
        CHECK (method IN ('CASH', 'UPI', 'BANK', 'OTHER')),
    CONSTRAINT chk_booking_payment_amount CHECK (amount >= 0),
    CONSTRAINT chk_booking_payment_reversal_reason
        CHECK ((reversal_of_payment_id IS NULL AND reason IS NULL)
            OR (reversal_of_payment_id IS NOT NULL AND reason IS NOT NULL))
);

-- ----------------------------
-- Driver settlement status (Phase 11)
-- Pending is created with new completions; paid details are recorded once settled.
-- ----------------------------
CREATE TABLE IF NOT EXISTS driver_settlements (
    booking_id      BIGINT          PRIMARY KEY,
    amount_owed     DECIMAL(10,2)   NOT NULL,
    status          VARCHAR(10)     NOT NULL DEFAULT 'PENDING',
    paid_date       DATE            NULL,
    method          VARCHAR(10)     NULL,
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP
                                      ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_driver_settlement_booking
        FOREIGN KEY (booking_id) REFERENCES bookings(id),
    CONSTRAINT chk_driver_settlement_status
        CHECK (status IN ('PENDING', 'PAID')),
    CONSTRAINT chk_driver_settlement_fields
        CHECK ((status = 'PENDING' AND paid_date IS NULL AND method IS NULL)
            OR (status = 'PAID' AND paid_date IS NOT NULL AND method IS NOT NULL)),
    CONSTRAINT chk_driver_settlement_method
        CHECK (method IS NULL OR method IN ('CASH', 'UPI', 'BANK', 'OTHER')),
    CONSTRAINT chk_driver_settlement_amount CHECK (amount_owed >= 0)
);

-- ----------------------------
-- Audited completion-data corrections for older completed bookings
-- ----------------------------
CREATE TABLE IF NOT EXISTS booking_completion_corrections (
    id                              BIGINT          AUTO_INCREMENT PRIMARY KEY,
    booking_id                      BIGINT          NOT NULL,
    owner_username                  VARCHAR(100)    NOT NULL,
    reason                          VARCHAR(500)    NOT NULL,
    corrected_at                    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    previous_agreed_fare            DECIMAL(10,2)   NULL,
    corrected_agreed_fare           DECIMAL(10,2)   NOT NULL,
    previous_driver_payout          DECIMAL(10,2)   NULL,
    corrected_driver_payout         DECIMAL(10,2)   NOT NULL,
    previous_actual_end_time        DATETIME        NULL,
    corrected_actual_end_time       DATETIME        NOT NULL,
    previous_extra_customer_charge  DECIMAL(10,2)   NULL,
    corrected_extra_customer_charge DECIMAL(10,2)   NOT NULL,
    previous_extra_driver_pay       DECIMAL(10,2)   NULL,
    corrected_extra_driver_pay      DECIMAL(10,2)   NOT NULL,
    previous_toll_amount            DECIMAL(10,2)   NULL,
    corrected_toll_amount           DECIMAL(10,2)   NOT NULL,
    previous_parking_amount         DECIMAL(10,2)   NULL,
    corrected_parking_amount        DECIMAL(10,2)   NOT NULL,
    previous_outstation_bata_days   INT             NULL,
    corrected_outstation_bata_days  INT             NOT NULL,
    KEY idx_booking_completion_corrections (booking_id, id),
    CONSTRAINT fk_booking_completion_correction_booking
    FOREIGN KEY (booking_id) REFERENCES bookings(id)
);

-- ----------------------------
-- Owner settings (business details and alert threshold)
-- ----------------------------
CREATE TABLE IF NOT EXISTS app_settings (
    setting_id              TINYINT         PRIMARY KEY,
    business_name           VARCHAR(150)    NOT NULL DEFAULT '',
    business_contact        VARCHAR(100)    NOT NULL DEFAULT '',
    unfilled_alert_minutes  INT             NOT NULL DEFAULT 30,
    CONSTRAINT chk_app_settings_singleton CHECK (setting_id = 1),
    CONSTRAINT chk_app_settings_alert_minutes
        CHECK (unfilled_alert_minutes BETWEEN 0 AND 10080)
);

INSERT IGNORE INTO app_settings
    (setting_id, business_name, business_contact, unfilled_alert_minutes)
VALUES (1, '', '', 30);

-- ----------------------------
-- Append-only booking status history
-- ----------------------------
CREATE TABLE IF NOT EXISTS booking_status_history (
    id              BIGINT          AUTO_INCREMENT PRIMARY KEY,
    booking_id      BIGINT          NOT NULL,
    from_status     VARCHAR(20)     NULL,
    to_status       VARCHAR(20)     NOT NULL,
    changed_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    owner_username  VARCHAR(100)    NOT NULL,
    note            VARCHAR(255)    NULL,
    KEY idx_booking_status_history (booking_id, id),
    CONSTRAINT fk_booking_status_history_booking
        FOREIGN KEY (booking_id) REFERENCES bookings(id)
);

-- ----------------------------
-- One-time public trip feedback
-- ----------------------------
CREATE TABLE IF NOT EXISTS feedback_tokens (
    id          BIGINT          AUTO_INCREMENT PRIMARY KEY,
    booking_id  BIGINT          NOT NULL,
    token_hash  CHAR(64)        NOT NULL UNIQUE,
    expires_at  DATETIME        NOT NULL,
    used_at     DATETIME        NULL,
    created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_feedback_tokens_booking (booking_id, id),
    CONSTRAINT fk_feedback_token_booking
        FOREIGN KEY (booking_id) REFERENCES bookings(id)
);

CREATE TABLE IF NOT EXISTS booking_feedback (
    booking_id    BIGINT          PRIMARY KEY,
    rating        TINYINT         NOT NULL,
    comment       VARCHAR(500)    NULL,
    submitted_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_booking_feedback_booking
        FOREIGN KEY (booking_id) REFERENCES bookings(id),
    CONSTRAINT chk_booking_feedback_rating CHECK (rating BETWEEN 1 AND 5)
);

-- ----------------------------
-- Saved drivers for repeat assignments (no ID numbers or surrogate IDs)
-- ----------------------------
CREATE TABLE IF NOT EXISTS saved_drivers (
    phone          VARCHAR(15)  PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    vehicle_number VARCHAR(20)  NULL,
    vehicle_model  VARCHAR(100) NULL,
    active         BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE KEY uq_saved_drivers_vehicle_number (vehicle_number)
);

-- ----------------------------
-- Owner notes for saved drivers
-- ----------------------------
CREATE TABLE IF NOT EXISTS saved_driver_notes (
    phone       VARCHAR(15)     PRIMARY KEY,
    owner_note  VARCHAR(500)    NOT NULL,
    updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP
                                  ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_saved_driver_note_driver
        FOREIGN KEY (phone) REFERENCES saved_drivers(phone)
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
