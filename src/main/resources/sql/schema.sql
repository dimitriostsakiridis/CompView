

-- ============================================================================
-- COMPVIEW - PostgreSQL DDL (9 Πίνακες σε 3NF)
-- Αρχείο: src/main/resources/sql/schema.sql
-- ============================================================================

-- Προαιρετικός καθαρισμός για επανεκτέλεση κατά τις δοκιμές:
-- DROP TABLE IF EXISTS system_log, request_item, report_request, room_inventory, component, room, app_user, department, campus CASCADE;

-- 1. CAMPUS
CREATE TABLE campus (
                        campus_id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        name      VARCHAR(150) NOT NULL,
                        location  VARCHAR(200)
);

-- 2. DEPARTMENT
CREATE TABLE department (
                            dept_id   INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                            campus_id INT          NOT NULL,
                            name      VARCHAR(150) NOT NULL,
                            code      VARCHAR(30)  NOT NULL UNIQUE,
                            CONSTRAINT fk_department_campus
                                FOREIGN KEY (campus_id) REFERENCES campus (campus_id)
                                    ON DELETE RESTRICT
);

-- 3. APP_USER
CREATE TABLE app_user (
                          user_id         INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                          dept_id         INT          NOT NULL,
                          registry_number VARCHAR(30)  NOT NULL UNIQUE,
                          first_name      VARCHAR(100) NOT NULL,
                          last_name       VARCHAR(100) NOT NULL,
                          username        VARCHAR(60)  NOT NULL UNIQUE,
                          password_hash   VARCHAR(255) NOT NULL,
                          role            VARCHAR(20)  NOT NULL,
                          CONSTRAINT fk_user_department
                              FOREIGN KEY (dept_id) REFERENCES department (dept_id)
                                  ON DELETE RESTRICT,
                          CONSTRAINT chk_user_role
                              CHECK (role IN ('PROFESSOR', 'LAB_MANAGER', 'ADMIN'))
);

-- 4. ROOM
CREATE TABLE room (
                      room_id             INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                      dept_id             INT          NOT NULL,
                      responsible_user_id INT          NOT NULL UNIQUE,
                      room_code           VARCHAR(30)  NOT NULL UNIQUE,
                      name                VARCHAR(150) NOT NULL,
                      CONSTRAINT fk_room_department
                          FOREIGN KEY (dept_id) REFERENCES department (dept_id)
                              ON DELETE RESTRICT,
                      CONSTRAINT fk_room_responsible_user
                          FOREIGN KEY (responsible_user_id) REFERENCES app_user (user_id)
                              ON DELETE RESTRICT
);

-- 5. COMPONENT
CREATE TABLE component (
                           component_id   INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           component_code VARCHAR(50)  NOT NULL UNIQUE,
                           name           VARCHAR(150) NOT NULL,
                           description    TEXT,
                           component_type VARCHAR(60)  NOT NULL
);

-- 6. ROOM_INVENTORY (Υλοποίηση M:N Αιθουσών - Εξαρτημάτων)
CREATE TABLE room_inventory (
                                room_id        INT NOT NULL,
                                component_id   INT NOT NULL,
                                total_quantity INT NOT NULL DEFAULT 0,
                                min_threshold  INT NOT NULL DEFAULT 0,
                                PRIMARY KEY (room_id, component_id),
                                CONSTRAINT fk_inventory_room
                                    FOREIGN KEY (room_id) REFERENCES room (room_id)
                                        ON DELETE CASCADE,
                                CONSTRAINT fk_inventory_component
                                    FOREIGN KEY (component_id) REFERENCES component (component_id)
                                        ON DELETE RESTRICT,
                                CONSTRAINT chk_inventory_quantity
                                    CHECK (total_quantity >= 0),
                                CONSTRAINT chk_inventory_threshold
                                    CHECK (min_threshold >= 0)
);

-- 7. REPORT_REQUEST (Κεφαλίδα Αιτήσεων & Κινήσεων)
CREATE TABLE report_request (
                                report_id      INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                requester_id   INT         NOT NULL,
                                recipient_id   INT         NOT NULL,
                                source_room_id INT,
                                target_room_id INT,
                                action_type    VARCHAR(30) NOT NULL,
                                content        TEXT,
                                status         VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                                created_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                CONSTRAINT fk_request_requester
                                    FOREIGN KEY (requester_id) REFERENCES app_user (user_id)
                                        ON DELETE RESTRICT,
                                CONSTRAINT fk_request_recipient
                                    FOREIGN KEY (recipient_id) REFERENCES app_user (user_id)
                                        ON DELETE RESTRICT,
                                CONSTRAINT fk_request_source_room
                                    FOREIGN KEY (source_room_id) REFERENCES room (room_id)
                                        ON DELETE RESTRICT,
                                CONSTRAINT fk_request_target_room
                                    FOREIGN KEY (target_room_id) REFERENCES room (room_id)
                                        ON DELETE RESTRICT,
                                CONSTRAINT chk_request_action_type
                                    CHECK (action_type IN (
                                                           'INTER_ROOM_SUPPLY',
                                                           'UNIVERSITY_SHORTAGE',
                                                           'RECEIPT',
                                                           'DESTRUCTION',
                                                           'RESERVATION'
                                        )),
                                CONSTRAINT chk_request_status
                                    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
                                CONSTRAINT chk_request_rooms_by_action
                                    CHECK (
                                        (action_type = 'INTER_ROOM_SUPPLY'
                                            AND source_room_id IS NOT NULL
                                            AND target_room_id IS NOT NULL
                                            AND source_room_id <> target_room_id)
                                            OR (action_type IN ('UNIVERSITY_SHORTAGE', 'RECEIPT')
                                            AND target_room_id IS NOT NULL)
                                            OR (action_type IN ('DESTRUCTION', 'RESERVATION')
                                            AND source_room_id IS NOT NULL)
                                        )
);

-- 8. REQUEST_ITEM (Γραμμές Εξαρτημάτων Αίτησης - Master-Detail)
CREATE TABLE request_item (
                              report_id    INT NOT NULL,
                              component_id INT NOT NULL,
                              quantity     INT NOT NULL,
                              PRIMARY KEY (report_id, component_id),
                              CONSTRAINT fk_item_report
                                  FOREIGN KEY (report_id) REFERENCES report_request (report_id)
                                      ON DELETE CASCADE,
                              CONSTRAINT fk_item_component
                                  FOREIGN KEY (component_id) REFERENCES component (component_id)
                                      ON DELETE RESTRICT,
                              CONSTRAINT chk_item_quantity
                                  CHECK (quantity > 0)
);

-- 9. SYSTEM_LOG (Read-only Audit Log — τροφοδοτείται αποκλειστικά από Trigger)
CREATE TABLE system_log (
                            log_id              INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                            report_id           INT,
                            actor_user_id       INT,
                            responsible_user_id INT,
                            action_type         VARCHAR(30),
                            old_status          VARCHAR(20),
                            new_status          VARCHAR(20),
                            details             TEXT,
                            logged_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Ευρετήρια για ταχύτερη εκτέλεση των δυναμικών ερωτημάτων
CREATE INDEX idx_report_request_status ON report_request (status);
CREATE INDEX idx_report_request_action_date ON report_request (action_type, created_at);
CREATE INDEX idx_report_request_rooms ON report_request (source_room_id, target_room_id);
CREATE INDEX idx_system_log_logged_at ON system_log (logged_at DESC);