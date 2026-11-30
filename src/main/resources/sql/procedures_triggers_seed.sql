-- ============================================================================
--  compview — PostgreSQL automation layer & seed data
--  File: src/main/resources/sql/procedures_triggers_seed.sql
--
--  Aligned 1:1 with the existing schema (see src/main/resources/sql/schema.sql):
--
--    campus(campus_id, name, location)
--    department(dept_id, campus_id, name, code)
--    app_user(user_id, dept_id, registry_number, first_name, last_name,
--             username, password_hash, role)
--    room(room_id, dept_id, responsible_user_id, room_code, name)
--    component(component_id, component_code, name, description, component_type)
--    room_inventory(room_id, component_id, total_quantity, min_threshold)
--    report_request(report_id, requester_id, recipient_id, source_room_id,
--                   target_room_id, action_type, content, status, created_at)
--    request_item(report_id, component_id, quantity)
--    system_log(log_id, report_id, actor_user_id, responsible_user_id,
--               action_type, old_status, new_status, details, logged_at)
--
--  NOTE: report_request has no approver column. process_request_approval()
--  therefore validates p_approver_id against app_user but cannot persist it;
--  the audit trigger records the requester as actor and the recipient as the
--  responsible user.
--
--  This script resets the data before seeding: procedures/triggers are
--  re-created and every table is TRUNCATEd (RESTART IDENTITY CASCADE) at the
--  start of the seed section, after which the seed rows are re-inserted with
--  explicit ids (OVERRIDING SYSTEM VALUE).
-- ============================================================================

BEGIN;

-- ============================================================================
--  1. process_request_approval(p_report_id INT, p_approver_id INT)
--
--  Approves a PENDING report_request inside a single transaction.
--  * Locks the request row (FOR UPDATE) and re-reads its status/action.
--  * Iterates request_item ordered by component_id.
--  * Validates stock for the actions that consume stock
--      INTER_ROOM_SUPPLY -> source room must have enough
--      DESTRUCTION       -> source room must have enough
--      RESERVATION       -> source room must have enough (soft hold, no qty change)
--    and applies the movement:
--      INTER_ROOM_SUPPLY -> source -= qty, target += qty (upsert)
--      UNIVERSITY_SHORTAGE / RECEIPT -> destination += qty (incoming supply)
--      DESTRUCTION       -> source -= qty
--  * Any shortage raises an EXCEPTION, so the whole CALL is rolled back.
--  * Finally sets status = 'APPROVED'; the AFTER UPDATE trigger writes the
--    audit row automatically.
-- ============================================================================
CREATE OR REPLACE PROCEDURE process_request_approval(p_report_id INTEGER, p_approver_id INTEGER)
    LANGUAGE plpgsql
AS $$
DECLARE
    v_status          report_request.status%TYPE;
    v_action          report_request.action_type%TYPE;
    v_source_room     INT;
    v_target_room     INT;
    v_destination     INT;
    v_item            RECORD;
    v_available       INT;
    v_min_threshold   INT;
    v_approver_exists BOOLEAN;
BEGIN
    -- ---------------------------------------------------------------- lock --
    SELECT status, action_type, source_room_id, target_room_id
      INTO v_status, v_action, v_source_room, v_target_room
      FROM report_request
     WHERE report_id = p_report_id
       FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Report request % was not found.', p_report_id
            USING ERRCODE = 'P0002';
    END IF;

    IF v_status IS DISTINCT FROM 'PENDING' THEN
        RAISE EXCEPTION 'Report request % cannot be approved: current status is %, expected PENDING.',
            p_report_id, v_status
            USING ERRCODE = 'P0001';
    END IF;

    SELECT EXISTS (SELECT 1 FROM app_user WHERE user_id = p_approver_id)
      INTO v_approver_exists;

    IF NOT v_approver_exists THEN
        RAISE EXCEPTION 'Approver % does not exist.', p_approver_id
            USING ERRCODE = 'P0001';
    END IF;

    -- ------------------------------------------------------- line by line --
    FOR v_item IN
        SELECT component_id, quantity
          FROM request_item
         WHERE report_id = p_report_id
         ORDER BY component_id
    LOOP
        IF v_item.quantity IS NULL OR v_item.quantity <= 0 THEN
            RAISE EXCEPTION 'Report request % has an invalid quantity (%) for component %.',
                p_report_id, v_item.quantity, v_item.component_id
                USING ERRCODE = 'P0001';
        END IF;

        v_available     := NULL;
        v_min_threshold := 0;

        -- ---- stock check for the actions that take units out of a room ----
        IF v_action IN ('INTER_ROOM_SUPPLY', 'DESTRUCTION', 'RESERVATION') THEN
            IF v_source_room IS NULL THEN
                RAISE EXCEPTION 'Action % requires a source room (request %, component %).',
                    v_action, p_report_id, v_item.component_id
                    USING ERRCODE = 'P0001';
            END IF;

            SELECT total_quantity, min_threshold
              INTO v_available, v_min_threshold
              FROM room_inventory
             WHERE room_id = v_source_room
               AND component_id = v_item.component_id
               FOR UPDATE;

            IF NOT FOUND THEN
                RAISE EXCEPTION 'No room_inventory row for room % and component %.',
                    v_source_room, v_item.component_id
                    USING ERRCODE = 'P0001';
            END IF;

            IF v_available < v_item.quantity THEN
                RAISE EXCEPTION
                    'Insufficient stock for component % in room %: available %, requested %.',
                    v_item.component_id, v_source_room, v_available, v_item.quantity
                    USING ERRCODE = 'P0001';
            END IF;
        END IF;

        -- ------------------------------------------- apply the movement ----
        IF v_action = 'INTER_ROOM_SUPPLY' THEN
            IF v_target_room IS NULL THEN
                RAISE EXCEPTION 'INTER_ROOM_SUPPLY requires a target room (request %).', p_report_id
                    USING ERRCODE = 'P0001';
            END IF;

            IF v_target_room = v_source_room THEN
                RAISE EXCEPTION 'INTER_ROOM_SUPPLY source and target room are the same (%) for request %.',
                    v_source_room, p_report_id
                    USING ERRCODE = 'P0001';
            END IF;

            UPDATE room_inventory
               SET total_quantity = total_quantity - v_item.quantity
             WHERE room_id = v_source_room
               AND component_id = v_item.component_id;

            INSERT INTO room_inventory (room_id, component_id, total_quantity, min_threshold)
            VALUES (v_target_room, v_item.component_id, v_item.quantity, v_min_threshold)
            ON CONFLICT (room_id, component_id) DO UPDATE
               SET total_quantity = room_inventory.total_quantity + EXCLUDED.total_quantity;

        ELSIF v_action IN ('UNIVERSITY_SHORTAGE', 'RECEIPT') THEN
            -- Incoming supply: the units land in the target room (fallback:
            -- the room recorded as source, for legacy rows).
            v_destination := COALESCE(v_target_room, v_source_room);

            IF v_destination IS NULL THEN
                RAISE EXCEPTION 'Action % requires a destination room (request %, component %).',
                    v_action, p_report_id, v_item.component_id
                    USING ERRCODE = 'P0001';
            END IF;

            INSERT INTO room_inventory (room_id, component_id, total_quantity, min_threshold)
            VALUES (v_destination, v_item.component_id, v_item.quantity, 0)
            ON CONFLICT (room_id, component_id) DO UPDATE
               SET total_quantity = room_inventory.total_quantity + EXCLUDED.total_quantity;

        ELSIF v_action = 'DESTRUCTION' THEN
            UPDATE room_inventory
               SET total_quantity = total_quantity - v_item.quantity
             WHERE room_id = v_source_room
               AND component_id = v_item.component_id;

        ELSIF v_action = 'RESERVATION' THEN
            -- Availability was validated above. A reservation is a soft hold:
            -- there is no reserved_quantity column, so quantities stay as-is.
            NULL;

        ELSE
            RAISE EXCEPTION 'Unsupported action_type % on report request %.', v_action, p_report_id
                USING ERRCODE = 'P0001';
        END IF;
    END LOOP;

    -- ------------------------------------------------------------- approve --
    UPDATE report_request
       SET status = 'APPROVED'
     WHERE report_id = p_report_id;

    RAISE NOTICE 'Report request % approved by user %.', p_report_id, p_approver_id;
END;
$$;


-- ============================================================================
--  2. check_and_create_shortage(p_room_id INT, p_component_id INT)
--
--  If room_inventory.total_quantity < min_threshold, creates (unless one
--  already exists) a PENDING UNIVERSITY_SHORTAGE request for that room and
--  component, addressed to an ADMIN user (both requester and recipient), with
--  a single request_item covering the missing quantity.
-- ============================================================================
CREATE OR REPLACE PROCEDURE check_and_create_shortage(p_room_id INTEGER, p_component_id INTEGER)
    LANGUAGE plpgsql
AS $$
DECLARE
    v_quantity    INT;
    v_threshold   INT;
    v_admin_id    INT;
    v_report_id   INT;
    v_already     BOOLEAN;
BEGIN
    SELECT total_quantity, min_threshold
      INTO v_quantity, v_threshold
      FROM room_inventory
     WHERE room_id = p_room_id
       AND component_id = p_component_id;

    IF NOT FOUND THEN
        RETURN; -- nothing tracked for this room/component
    END IF;

    IF v_quantity >= v_threshold THEN
        RETURN; -- stock is still sufficient
    END IF;

    -- De-duplicate: one open UNIVERSITY_SHORTAGE per room + component.
    SELECT EXISTS (
        SELECT 1
          FROM report_request rr
          JOIN request_item ri ON ri.report_id = rr.report_id
         WHERE rr.action_type = 'UNIVERSITY_SHORTAGE'
           AND rr.status = 'PENDING'
           AND rr.target_room_id = p_room_id
           AND ri.component_id = p_component_id
    ) INTO v_already;

    IF v_already THEN
        RETURN;
    END IF;

    SELECT user_id
      INTO v_admin_id
      FROM app_user
     WHERE role = 'ADMIN'
     ORDER BY user_id
     LIMIT 1;

    IF v_admin_id IS NULL THEN
        RAISE WARNING 'No ADMIN user found; cannot create a shortage request for room % / component %.',
            p_room_id, p_component_id;
        RETURN;
    END IF;

    INSERT INTO report_request (
        requester_id, recipient_id, source_room_id, target_room_id,
        action_type, content, status, created_at
    ) VALUES (
        v_admin_id, v_admin_id, NULL, p_room_id,
        'UNIVERSITY_SHORTAGE',
        format('Auto-generated shortage request: component %s in room %s is below its minimum threshold (%s < %s).',
               p_component_id, p_room_id, v_quantity, v_threshold),
        'PENDING', now()
    )
    RETURNING report_id INTO v_report_id;

    INSERT INTO request_item (report_id, component_id, quantity)
    VALUES (v_report_id, p_component_id, GREATEST(v_threshold - v_quantity, 1));

    RAISE NOTICE 'Shortage request % created for room % / component %.',
        v_report_id, p_room_id, p_component_id;
END;
$$;


-- ============================================================================
--  3. Trigger trg_audit_report_request
--     AFTER INSERT OR UPDATE OF status ON report_request
--     Writes every creation and every status transition to system_log.
-- ============================================================================
CREATE OR REPLACE FUNCTION fn_audit_report_request()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
DECLARE
    v_actor_id       INT;
    v_responsible_id INT;
BEGIN
    IF TG_OP = 'INSERT' THEN
        INSERT INTO system_log (
            report_id, actor_user_id, responsible_user_id,
            action_type, old_status, new_status, details, logged_at
        ) VALUES (
            NEW.report_id,
            NEW.requester_id,
            NEW.recipient_id,
            NEW.action_type,
            NULL,
            NEW.status,
            format('Report request #%s created with status %s.', NEW.report_id, NEW.status),
            now()
        );
        RETURN NEW;
    END IF;

    IF NEW.status IS DISTINCT FROM OLD.status THEN
        v_actor_id       := NEW.requester_id;
        v_responsible_id := NEW.recipient_id;

        INSERT INTO system_log (
            report_id, actor_user_id, responsible_user_id,
            action_type, old_status, new_status, details, logged_at
        ) VALUES (
            NEW.report_id,
            v_actor_id,
            v_responsible_id,
            NEW.action_type,
            OLD.status,
            NEW.status,
            format('Report request #%s status transition: %s -> %s.',
                   NEW.report_id, OLD.status, NEW.status),
            now()
        );
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_audit_report_request ON report_request;

CREATE TRIGGER trg_audit_report_request
    AFTER INSERT OR UPDATE OF status ON report_request
    FOR EACH ROW
    EXECUTE FUNCTION fn_audit_report_request();


-- ============================================================================
--  4. Trigger trg_inventory_shortage_check
--     AFTER UPDATE OF total_quantity ON room_inventory
--     Reuses check_and_create_shortage() so the shortage request is created
--     atomically with the stock change (any later approval decrement included).
-- ============================================================================
CREATE OR REPLACE FUNCTION fn_inventory_shortage_check()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.total_quantity < NEW.min_threshold THEN
        CALL check_and_create_shortage(NEW.room_id, NEW.component_id);
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_inventory_shortage_check ON room_inventory;

CREATE TRIGGER trg_inventory_shortage_check
    AFTER UPDATE OF total_quantity ON room_inventory
    FOR EACH ROW
    WHEN (NEW.total_quantity < NEW.min_threshold)
    EXECUTE FUNCTION fn_inventory_shortage_check();


-- ============================================================================
--  5. Seed data
-- ============================================================================

-- Clean slate on every run: wipe all application data and restart the
-- IDENTITY counters, so the script can be re-executed without duplicate-key
-- or sequence conflicts. CASCADE also clears any table that references the
-- listed ones; the sequences are re-synced to the explicit ids at the end of
-- this section.
TRUNCATE TABLE
    system_log,
    request_item,
    report_request,
    room_inventory,
    component,
    room,
    app_user,
    department,
    campus
    RESTART IDENTITY CASCADE;

-- ---------------------------------------------------------------- campus ----
INSERT INTO campus (campus_id, name, location) OVERRIDING SYSTEM VALUE VALUES
    (1, 'Πανεπιστήμιο Δυτικής Αττικής', 'Πανεπιστημιούπολη Άλσους Αιγάλεω, 122 43')
ON CONFLICT (campus_id) DO NOTHING;

-- ------------------------------------------------------------ department ----
INSERT INTO department (dept_id, campus_id, name, code) OVERRIDING SYSTEM VALUE VALUES
    (1, 1, 'Τμήμα Μηχανικών Πληροφορικής και Υπολογιστών', 'CS')
ON CONFLICT (dept_id) DO NOTHING;

-- -------------------------------------------------------------- app_user ----
-- password_hash values are placeholders; replace with real bcrypt hashes.
-- Layout required by the seed:
--   user_id 1      -> ADMIN
--   user_id 2..7   -> six distinct LAB_MANAGERs, one responsible for each room
--                     (room.responsible_user_id is UNIQUE, so a lab manager
--                     must never be responsible for two rooms)
--   user_id 8+     -> PROFESSORs
INSERT INTO app_user (user_id, dept_id, registry_number, first_name, last_name, username, password_hash, role) OVERRIDING SYSTEM VALUE VALUES
    -- ADMIN
    (1,  1, 'ADM2020001', 'Διαχειριστής', 'Συστήματος',   'admin',             '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000001', 'ADMIN'),
    -- LAB_MANAGERs 2..7 — one per room, all distinct
    (2,  1, 'IT2021002',  'Μαρία',        'Αντωνίου',      'lab.manager.a',     '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000002', 'LAB_MANAGER'),
    (3,  1, 'IT2021003',  'Γιώργος',      'Βασιλείου',     'lab.manager.b',     '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000003', 'LAB_MANAGER'),
    (4,  1, 'IT2021004',  'Δημήτρης',     'Κωνσταντίνου',  'lab.manager.c',     '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000004', 'LAB_MANAGER'),
    (5,  1, 'IT2021005',  'Σοφία',        'Παπαδοπούλου',  'lab.manager.d',     '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000005', 'LAB_MANAGER'),
    (6,  1, 'IT2021006',  'Άννα',         'Νικολάου',      'lab.manager.e',     '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000006', 'LAB_MANAGER'),
    (7,  1, 'IT2021007',  'Κώστας',       'Γεωργίου',      'lab.manager.f',     '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000007', 'LAB_MANAGER'),
    -- PROFESSORs 8+
    (8,  1, 'IT2021008',  'Νίκος',        'Παπαδόπουλος',  'prof.papadopoulos', '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000008', 'PROFESSOR'),
    (9,  1, 'IT2021009',  'Ελένη',        'Καραγιάννη',    'prof.karagiannis',  '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000009', 'PROFESSOR'),
    (10, 1, 'IT2021010',  'Ιωάννης',      'Μιχαηλίδης',    'prof.michaelidis',  '$2a$10$PLACEHOLDER.HASH.REPLACE.ME.000010', 'PROFESSOR')
ON CONFLICT (user_id) DO NOTHING;

-- ------------------------------------------------------------------ room ----
-- responsible_user_id is UNIQUE (1:1 room <-> responsible lab manager):
-- every room gets a different LAB_MANAGER, ids 2..7.
INSERT INTO room (room_id, dept_id, responsible_user_id, room_code, name) OVERRIDING SYSTEM VALUE VALUES
    (1, 1, 2, 'E-201', 'Εργαστήριο Ηλεκτρονικής'),
    (2, 1, 3, 'E-202', 'Εργαστήριο Ψηφιακών Συστημάτων'),
    (3, 1, 4, 'E-203', 'Εργαστήριο Μικροελεγκτών'),
    (4, 1, 5, 'E-204', 'Εργαστήριο Αναλογικών Κυκλωμάτων'),
    (5, 1, 6, 'E-205', 'Εργαστήριο Σχεδίασης PCB'),
    (6, 1, 7, 'E-206', 'Αποθήκη Εξαρτημάτων')
ON CONFLICT (room_id) DO NOTHING;

-- ------------------------------------------------------------- component ----
INSERT INTO component (component_id, component_code, name, description, component_type) OVERRIDING SYSTEM VALUE VALUES
    (1,  'R-100',   'Αντιστάσεις 1/4W 220Ω',        'Άνθρακα αντιστάσεις 220Ω ±5% 250mW για βασικά κυκλώματα LED.', 'PASSIVE'),
    (2,  'R-101',   'Αντιστάσεις 1/4W 10kΩ',        'Pull-up / pull-down αντιστάσεις 10kΩ ±5% 250mW.',              'PASSIVE'),
    (3,  'C-100',   'Πυκνωτές κεραμικοί 100nF',     'Πυκνωτές αποσβέσεων 100nF 50V X7R.',                          'PASSIVE'),
    (4,  'C-101',   'Ηλεκτρολυτικοί πυκνωτές 470µF', 'Ηλεκτρολυτικοί 470µF 25V 105°C για φίλτρα τροφοδοσίας.',      'PASSIVE'),
    (5,  'LED-100', 'LED κόκκινο 5mm',              'Ενδεικτικά LED 2.0V 20mA 625nm.',                              'DISCRETE'),
    (6,  'D-100',   'Δίοδοι 1N4148',                'Δίοδοι σήματος 100V 200mA 4ns (DO-35).',                       'DISCRETE'),
    (7,  'Q-100',   'Τρανζίστορ BC547',             'NPN 45V 100mA hFE 110-800 (TO-92).',                            'DISCRETE'),
    (8,  'IC-100',  'Χρονικό NE555',                'Χρονικό ολοκληρωμένο 4.5-16V (DIP-8).',                        'IC'),
    (9,  'IC-101',  'Τελεστικός ενισχυτής LM358',   'Dual op-amp 3-32V (DIP-8).',                                   'IC'),
    (10, 'IC-102',  'Μικροελεγκτής ATmega328P',     '8-bit AVR 32KB Flash 20MHz (DIP-28).',                         'IC'),
    (11, 'IC-103',  'Τετραπλό NAND 74HC00',         'Τέσσερις πύλες NAND CMOS 2V-6V (DIP-14).',                     'IC'),
    (12, 'CN-100',  'Βύσμα αρσενικό 40 pin',        'Ακροδέκτες 40-pin 2.54mm για πλακέτες και breadboard.',        'CONNECTOR'),
    (13, 'BD-100',  'Breadboard 830 σημείων',       'Επαναχρησιμοποιούμενη πλακέτα πρωτοτύπων 830 tie-point.',      'BOARD'),
    (14, 'WS-100',  'Jumper wires σετ',             '40 καλώδια αρσενικό-αρσενικό 20cm.',                           'CONNECTOR'),
    (15, 'PCB-100', 'Πλακέτα PCB 5x7cm',            'Διάτρητη επιμεταλλωμένη πλακέτα FR4 1.6mm.',                   'BOARD')
ON CONFLICT (component_id) DO NOTHING;

-- ---------------------------------------------------------- room_inventory ----
-- Several rows are intentionally below min_threshold.
INSERT INTO room_inventory (room_id, component_id, total_quantity, min_threshold) VALUES
    -- E-201
    (1, 1, 120,  50), (1, 2,  80,  50), (1, 3, 200, 100),
    (1, 4,  45,  20), (1, 5, 300, 100), (1, 7,  20,  25),  -- LOW
    (1, 8,  10,  15),                                      -- LOW
    (1, 13,  6,   3), (1, 14, 12,   5),
    -- E-202
    (2, 1,  60,  50), (2, 3, 150, 100), (2, 6,  90,  40),
    (2, 7,  55,  25), (2, 9,   5,  10),                    -- LOW
    (2, 10,  8,   5), (2, 11, 40,  20), (2, 12, 15,  10),
    -- E-203
    (3, 5, 180, 100), (3, 8,  30,  15), (3, 10,  3,   5),  -- LOW
    (3, 11, 25,  20), (3, 14,  8,   5),
    -- E-204
    (4, 2,  40,  50),                                      -- LOW
    (4, 4,  30,  20), (4, 6, 120,  40), (4, 9,  22,  10),
    (4, 15, 10,   4),
    -- E-205
    (5, 1,  35,  50),                                      -- LOW
    (5, 12, 60,  25), (5, 13,  4,   3), (5, 15, 18,   6),
    -- E-206 (κεντρική αποθήκη)
    (6, 1, 500, 200), (6, 2, 400, 200), (6, 3, 600, 300),
    (6, 4, 150,  50), (6, 5, 800, 300), (6, 6, 500, 200),
    (6, 7, 250, 100), (6, 8, 120,  50), (6, 9,  90,  50),
    (6, 10, 60,  30), (6, 11, 200, 80), (6, 12, 300, 100),
    (6, 13, 25,  10), (6, 14, 40,  15), (6, 15, 70,  20)
ON CONFLICT (room_id, component_id) DO NOTHING;

-- --------------------------------------------------------- report_request ----
-- #3 is left PENDING and approved further below through the procedure, so the
-- seed also exercises the automation end-to-end. Requests are addressed to the
-- ADMIN user (recipient_id = 1); requesters are the seed users (professors and
-- the responsible lab manager of the room involved).
INSERT INTO report_request (
    report_id, requester_id, recipient_id, source_room_id, target_room_id,
    action_type, content, status, created_at
) OVERRIDING SYSTEM VALUE VALUES
    (1, 8, 1, 1, 2,
     'INTER_ROOM_SUPPLY',
     'Μεταφορά πυκνωτών και NE555 από το E-201 στο E-202 για την εργαστηριακή άσκηση 3.',
     'PENDING', now() - INTERVAL '2 days'),

    (2, 9, 1, 3, NULL,
     'DESTRUCTION',
     'Καταστροφή καμένων LED ύστερα από λανθασμένη πολικότητα στην άσκηση 5.',
     'PENDING', now() - INTERVAL '1 day'),

    (3, 2, 1, NULL, 1,
     'RECEIPT',
     'Παραλαβή αντιστάσεων 220Ω από την κεντρική αποθήκη.',
     'PENDING', now() - INTERVAL '6 hours'),

    (4, 10, 1, 4, NULL,
     'RESERVATION',
     'Δέσμευση 5 τεμαχίων LM358 για αυριανή επίδειξη.',
     'REJECTED', now() - INTERVAL '5 days')
ON CONFLICT (report_id) DO NOTHING;

-- ------------------------------------------------------------ request_item ----
INSERT INTO request_item (report_id, component_id, quantity) VALUES
    (1, 3, 20),
    (1, 8,  5),
    (2, 5, 25),
    (3, 7, 40),
    (4, 9,  5)
ON CONFLICT (report_id, component_id) DO NOTHING;

-- --------------------------------------------------------------------------
-- Sync every IDENTITY sequence with the explicit ids inserted above, so the
-- next value generated by Hibernate (or by any later INSERT in this script /
-- a trigger) is the next free id and does not collide with the seed rows.
--
-- room_inventory and request_item need no entry here: their primary keys are
-- composite (room_id, component_id) / (report_id, component_id) and contain
-- no IDENTITY column.
-- --------------------------------------------------------------------------
SELECT setval(pg_get_serial_sequence('campus',         'campus_id'),    COALESCE((SELECT MAX(campus_id)     FROM campus),         1));
SELECT setval(pg_get_serial_sequence('department',     'dept_id'),      COALESCE((SELECT MAX(dept_id)       FROM department),     1));
SELECT setval(pg_get_serial_sequence('app_user',       'user_id'),      COALESCE((SELECT MAX(user_id)       FROM app_user),       1));
SELECT setval(pg_get_serial_sequence('room',           'room_id'),      COALESCE((SELECT MAX(room_id)       FROM room),           1));
SELECT setval(pg_get_serial_sequence('component',      'component_id'), COALESCE((SELECT MAX(component_id)  FROM component),      1));
SELECT setval(pg_get_serial_sequence('report_request', 'report_id'),    COALESCE((SELECT MAX(report_id)     FROM report_request), 1));
SELECT setval(pg_get_serial_sequence('system_log',     'log_id'),       COALESCE((SELECT MAX(log_id)        FROM system_log),     1));

-- Approve the seeded RECEIPT request through the real procedure (only when it
-- is still PENDING, so re-running this script is safe). Approver: ADMIN (1).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM report_request WHERE report_id = 3 AND status = 'PENDING') THEN
        CALL process_request_approval(3, 1);
    END IF;
END;
$$;

-- --------------------------------------------------------------------------
-- Optional: demonstrate the automatic shortage detection on the seeded
-- low-stock rows. Uncomment to generate the PENDING UNIVERSITY_SHORTAGE
-- requests immediately instead of waiting for the next stock decrease.
--
-- CALL check_and_create_shortage(1, 7);
-- CALL check_and_create_shortage(2, 9);
-- CALL check_and_create_shortage(3, 10);
-- --------------------------------------------------------------------------

COMMIT;

-- ============================================================================
--  Usage
--    CALL process_request_approval(1, 1);      -- approve request #1 as admin
--    CALL check_and_create_shortage(1, 7);     -- manual shortage check
-- ============================================================================
