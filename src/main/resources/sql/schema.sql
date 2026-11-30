-- ============================================================================
--  compview — reference DDL for the existing PostgreSQL schema
--  File: src/main/resources/sql/schema.sql
--
--  This is a REFERENCE copy of the schema already present in the database.
--  It is not executed by the application; it documents the exact columns the
--  JPA entities (com.example.compview.model) are mapped to.
--
--  The CREATE statements are written with IF NOT EXISTS so the file can also
--  be used to bootstrap an empty database without touching an existing one.
-- ============================================================================

-- ------------------------------------------------------------------- campus --
CREATE TABLE IF NOT EXISTS campus (
    campus_id SERIAL PRIMARY KEY,
    name      VARCHAR(150) NOT NULL,
    location  VARCHAR(255)
);

-- --------------------------------------------------------------- department --
CREATE TABLE IF NOT EXISTS department (
    dept_id   SERIAL PRIMARY KEY,
    campus_id INTEGER REFERENCES campus (campus_id),
    name      VARCHAR(150) NOT NULL,
    code      VARCHAR(20) UNIQUE
);

-- ----------------------------------------------------------------- app_user --
CREATE TABLE IF NOT EXISTS app_user (
    user_id         SERIAL PRIMARY KEY,
    dept_id         INTEGER REFERENCES department (dept_id),
    registry_number VARCHAR(30) UNIQUE,
    first_name      VARCHAR(80),
    last_name       VARCHAR(80),
    username        VARCHAR(60) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(20) NOT NULL
                    CHECK (role IN ('PROFESSOR', 'LAB_MANAGER', 'ADMIN'))
);

-- --------------------------------------------------------------------- room --
CREATE TABLE IF NOT EXISTS room (
    room_id             SERIAL PRIMARY KEY,
    dept_id             INTEGER REFERENCES department (dept_id),
    responsible_user_id INTEGER REFERENCES app_user (user_id),
    room_code           VARCHAR(20) NOT NULL UNIQUE,
    name                VARCHAR(120)
);

-- ---------------------------------------------------------------- component --
CREATE TABLE IF NOT EXISTS component (
    component_id   SERIAL PRIMARY KEY,
    component_code VARCHAR(40) NOT NULL UNIQUE,
    name           VARCHAR(150) NOT NULL,
    description    TEXT,
    component_type VARCHAR(40)
);

-- ----------------------------------------------------------- room_inventory --
CREATE TABLE IF NOT EXISTS room_inventory (
    room_id        INTEGER NOT NULL REFERENCES room (room_id),
    component_id   INTEGER NOT NULL REFERENCES component (component_id),
    total_quantity INTEGER NOT NULL DEFAULT 0,
    min_threshold  INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (room_id, component_id)
);

-- ----------------------------------------------------------- report_request --
CREATE TABLE IF NOT EXISTS report_request (
    report_id     SERIAL PRIMARY KEY,
    requester_id  INTEGER NOT NULL REFERENCES app_user (user_id),
    recipient_id  INTEGER REFERENCES app_user (user_id),
    source_room_id INTEGER REFERENCES room (room_id),
    target_room_id INTEGER REFERENCES room (room_id),
    action_type   VARCHAR(30) NOT NULL,
    content       TEXT,
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                  CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    created_at    TIMESTAMP NOT NULL DEFAULT now()
);

-- -------------------------------------------------------------- request_item --
CREATE TABLE IF NOT EXISTS request_item (
    report_id    INTEGER NOT NULL REFERENCES report_request (report_id) ON DELETE CASCADE,
    component_id INTEGER NOT NULL REFERENCES component (component_id),
    quantity     INTEGER NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (report_id, component_id)
);

-- ---------------------------------------------------------------- system_log --
CREATE TABLE IF NOT EXISTS system_log (
    log_id              BIGSERIAL PRIMARY KEY,
    report_id           INTEGER REFERENCES report_request (report_id),
    actor_user_id       INTEGER REFERENCES app_user (user_id),
    responsible_user_id INTEGER REFERENCES app_user (user_id),
    action_type         VARCHAR(30),
    old_status          VARCHAR(20),
    new_status          VARCHAR(20),
    details             TEXT,
    logged_at           TIMESTAMP NOT NULL DEFAULT now()
);

-- ------------------------------------------------------------------ indexes --
CREATE INDEX IF NOT EXISTS idx_room_inventory_component ON room_inventory (component_id);
CREATE INDEX IF NOT EXISTS idx_report_request_status     ON report_request (status);
CREATE INDEX IF NOT EXISTS idx_report_request_requester  ON report_request (requester_id);
CREATE INDEX IF NOT EXISTS idx_system_log_report         ON system_log (report_id);
CREATE INDEX IF NOT EXISTS idx_system_log_logged_at      ON system_log (logged_at);
