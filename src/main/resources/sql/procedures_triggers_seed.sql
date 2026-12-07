
-- ============================================================================
-- COMPVIEW - Stored Procedures, Triggers & Seed Data (PostgreSQL)
-- Αρχείο: src/main/resources/sql/procedures_triggers_seed.sql
-- ============================================================================

-- ============================================================================
-- 1. STORED PROCEDURE 1: Έλεγχος & Δημιουργία Αυτόματου Αιτήματος Έλλειψης
-- ============================================================================
CREATE OR REPLACE PROCEDURE check_and_create_shortage(
    p_room_id      INT,
    p_component_id INT
)
LANGUAGE plpgsql
AS $$
DECLARE
v_qty           INT;
    v_threshold     INT;
    v_responsible   INT;
    v_admin_id      INT;
    v_existing_req  INT;
    v_new_report_id INT;
    v_needed_qty    INT;
BEGIN
SELECT ri.total_quantity, ri.min_threshold, r.responsible_user_id
INTO v_qty, v_threshold, v_responsible
FROM room_inventory ri
         JOIN room r ON r.room_id = ri.room_id
WHERE ri.room_id = p_room_id
  AND ri.component_id = p_component_id;

IF NOT FOUND THEN
        RETURN;
END IF;

    -- Έλεγχος αν το απόθεμα έπεσε κάτω από το όριο ασφαλείας
    IF v_qty < v_threshold THEN
        -- Αποφυγή διπλότυπων αιτημάτων έλλειψης για την ίδια αίθουσα & εξάρτημα
SELECT rr.report_id
INTO v_existing_req
FROM report_request rr
         JOIN request_item req_i ON req_i.report_id = rr.report_id
WHERE rr.action_type = 'UNIVERSITY_SHORTAGE'
  AND rr.status = 'PENDING'
  AND rr.target_room_id = p_room_id
  AND req_i.component_id = p_component_id
    LIMIT 1;

IF v_existing_req IS NULL THEN
            -- Εύρεση παραλήπτη (ADMIN αποθήκης/τμήματος)
SELECT user_id
INTO v_admin_id
FROM app_user
WHERE role = 'ADMIN'
ORDER BY user_id
    LIMIT 1;

IF v_admin_id IS NOT NULL THEN
                v_needed_qty := GREATEST((2 * v_threshold) - v_qty, 1);

                -- Αιτών = υπεύθυνος της αίθουσας (v_responsible), Παραλήπτης = ADMIN
INSERT INTO report_request (
    requester_id,
    recipient_id,
    source_room_id,
    target_room_id,
    action_type,
    content,
    status
) VALUES (
             v_responsible,
             v_admin_id,
             NULL,
             p_room_id,
             'UNIVERSITY_SHORTAGE',
             'Αυτόματο αίτημα αναπλήρωσης: το απόθεμα (' || v_qty ||
             ') έπεσε κάτω από το ελάχιστο όριο (' || v_threshold || ').',
             'PENDING'
         )
    RETURNING report_id INTO v_new_report_id;

INSERT INTO request_item (report_id, component_id, quantity)
VALUES (v_new_report_id, p_component_id, v_needed_qty);
END IF;
END IF;
END IF;
END;
$$;

-- ============================================================================
-- 2. STORED PROCEDURE 2: Ατομική Επεξεργασία & Έγκριση Αιτήματος Αποθέματος
-- ============================================================================
CREATE OR REPLACE PROCEDURE process_request_approval(
    p_report_id   INT,
    p_approver_id INT
)
LANGUAGE plpgsql
AS $$
DECLARE
v_req         RECORD;
    v_item        RECORD;
    v_current_qty INT;
BEGIN
    -- Κλείδωμα της εγγραφής αίτησης ώστε να μην εγκριθεί διπλά από 2 νήματα
SELECT *
INTO v_req
FROM report_request
WHERE report_id = p_report_id
    FOR UPDATE;

IF NOT FOUND THEN
        RAISE EXCEPTION 'Η αίτηση #% δεν βρέθηκε.', p_report_id;
END IF;

    IF v_req.status <> 'PENDING' THEN
        RAISE EXCEPTION 'Η αίτηση #% έχει ήδη διεκπεραιωθεί (κατάσταση: %).', p_report_id, v_req.status;
END IF;

    -- Διάσχιση γραμμών ταξινομημένων κατά component_id για αποφυγή deadlocks
FOR v_item IN
SELECT component_id, quantity
FROM request_item
WHERE report_id = p_report_id
ORDER BY component_id
    LOOP
        -- Περίπτωση Α: Αφαίρεση από source_room_id
        IF v_req.action_type IN ('INTER_ROOM_SUPPLY', 'DESTRUCTION', 'RESERVATION') THEN
SELECT total_quantity
INTO v_current_qty
FROM room_inventory
WHERE room_id = v_req.source_room_id
  AND component_id = v_item.component_id
    FOR UPDATE;

IF NOT FOUND OR v_current_qty < v_item.quantity THEN
                RAISE EXCEPTION 'Ανεπαρκές απόθεμα στην αίθουσα #% για το εξάρτημα #% (Διαθέσιμο: %, Ζητούμενο: %).',
                    v_req.source_room_id, v_item.component_id, COALESCE(v_current_qty, 0), v_item.quantity;
END IF;

UPDATE room_inventory
SET total_quantity = total_quantity - v_item.quantity
WHERE room_id = v_req.source_room_id
  AND component_id = v_item.component_id;
END IF;

        -- Περίπτωση Β: Προσθήκη (upsert) στο target_room_id
        IF v_req.action_type IN ('INTER_ROOM_SUPPLY', 'UNIVERSITY_SHORTAGE', 'RECEIPT') THEN
            INSERT INTO room_inventory (room_id, component_id, total_quantity, min_threshold)
            VALUES (v_req.target_room_id, v_item.component_id, v_item.quantity, 10)
            ON CONFLICT (room_id, component_id)
            DO UPDATE SET total_quantity = room_inventory.total_quantity + EXCLUDED.total_quantity;
END IF;
END LOOP;

    -- Ενημέρωση κατάστασης σε APPROVED (ενεργοποιεί αυτόματα το trigger του system_log)
UPDATE report_request
SET status = 'APPROVED',
    recipient_id = COALESCE(p_approver_id, recipient_id)
WHERE report_id = p_report_id;
END;
$$;

-- ============================================================================
-- 3. TRIGGER 1: Αυτόματη Καταγραφή Ιστορικού στον SYSTEM_LOG
-- ============================================================================
CREATE OR REPLACE FUNCTION fn_audit_report_request()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
v_room_id     INT;
    v_responsible INT;
BEGIN
    v_room_id := COALESCE(NEW.source_room_id, NEW.target_room_id);

SELECT responsible_user_id
INTO v_responsible
FROM room
WHERE room_id = v_room_id;

IF TG_OP = 'INSERT' THEN
        INSERT INTO system_log (
            report_id, actor_user_id, responsible_user_id,
            action_type, old_status, new_status, details
        ) VALUES (
            NEW.report_id, NEW.requester_id, v_responsible,
            NEW.action_type, NULL, NEW.status,
            'Δημιουργία νέας αίτησης (' || NEW.action_type || ')'
        );
    ELSIF TG_OP = 'UPDATE' AND OLD.status IS DISTINCT FROM NEW.status THEN
        INSERT INTO system_log (
            report_id, actor_user_id, responsible_user_id,
            action_type, old_status, new_status, details
        ) VALUES (
            NEW.report_id, NEW.recipient_id, v_responsible,
            NEW.action_type, OLD.status, NEW.status,
            'Αλλαγή κατάστασης αίτησης από ' || OLD.status || ' σε ' || NEW.status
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
-- 4. TRIGGER 2: Αυτόματος Έλεγχος Ορίου Ασφαλείας (min_threshold)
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
    EXECUTE FUNCTION fn_inventory_shortage_check();

-- ============================================================================
-- 5. ΑΡΧΙΚΑ ΔΕΔΟΜΕΝΑ (SEED DATA)
-- ============================================================================

-- Campus & Τμήμα
INSERT INTO campus (campus_id, name, location)
    OVERRIDING SYSTEM VALUE VALUES
    (1, 'Πανεπιστημιούπολη Σίνδου - ΔΙ.ΠΑ.Ε.', 'Σίνδος, Θεσσαλονίκη');

INSERT INTO department (dept_id, campus_id, name, code)
    OVERRIDING SYSTEM VALUE VALUES
    (1, 1, 'Τμήμα Μηχανικών Πληροφορικής και Ηλεκτρονικών Συστημάτων', 'IEE');

-- Χρήστες (1 Admin, 1 Καθηγητής μαθήματος, 6 Υπεύθυνοι Αιθουσών 1:1)
INSERT INTO app_user (user_id, dept_id, registry_number, first_name, last_name, username, password_hash, role)
    OVERRIDING SYSTEM VALUE VALUES
                                (1, 1, 'ADM-001', 'Νικόλαος',  'Παπαδόπουλος', 'admin',     'admin123', 'ADMIN'),
                                (2, 1, 'PRF-101', 'Ελένη',     'Γεωργίου',     'professor', 'prof123',   'PROFESSOR'),
                                (3, 1, 'PRF-201', 'Γεώργιος',  'Κωνσταντίνου', 'prof201',   'prof123',  'LAB_MANAGER'),
                                (4, 1, 'PRF-202', 'Μαρία',     'Δημητρίου',    'prof202',   'prof123',  'LAB_MANAGER'),
                                (5, 1, 'PRF-203', 'Κων/νος',   'Αλεξίου',      'prof203',   'prof123',  'LAB_MANAGER'),
                                (6, 1, 'PRF-204', 'Σοφία',     'Νικολάου',     'prof204',   'prof123',  'LAB_MANAGER'),
                                (7, 1, 'PRF-205', 'Δημήτριος', 'Βασιλείου',    'prof205',   'prof123',  'LAB_MANAGER'),
                                (8, 1, 'PRF-206', 'Άννα',      'Μακρή',        'prof206',   'prof123',  'LAB_MANAGER');

-- 6 Εργαστηριακές Αίθουσες (E-201 έως E-206)
INSERT INTO room (room_id, dept_id, responsible_user_id, room_code, name)
    OVERRIDING SYSTEM VALUE VALUES
                                (1, 1, 3, 'E-201', 'Εργαστήριο Ψηφιακών Συστημάτων'),
                                (2, 1, 4, 'E-202', 'Εργαστήριο Ηλεκτρονικών Κυκλωμάτων'),
                                (3, 1, 5, 'E-203', 'Εργαστήριο Μικροελεγκτών & Ενσωματωμένων'),
                                (4, 1, 6, 'E-204', 'Εργαστήριο Τηλεπικοινωνιών'),
                                (5, 1, 7, 'E-205', 'Εργαστήριο Αυτοματισμών & Ρομποτικής'),
                                (6, 1, 8, 'E-206', 'Κεντρική Αποθήκη Εξαρτημάτων Τμήματος');

-- 10 Παθητικά Στοιχεία & Αναλώσιμα Πλακέτας
INSERT INTO component (component_id, component_code, name, description, component_type)
    OVERRIDING SYSTEM VALUE VALUES
                                (1,  'RES-220-1/4W',  'Αντίσταση 220Ω 0.25W',          'Αντίσταση άνθρακα 5% για LED και pull-up',      'Παθητικό Στοιχείο'),
                                (2,  'RES-1K-1/4W',   'Αντίσταση 1kΩ 0.25W',           'Αντίσταση γενικής χρήσης 5%',                   'Παθητικό Στοιχείο'),
                                (3,  'RES-10K-1/4W',  'Αντίσταση 10kΩ 0.25W',          'Αντίσταση pull-down / διαιρέτη τάσης',          'Παθητικό Στοιχείο'),
                                (4,  'CAP-100N-50V',  'Πυκνωτής Κεραμικός 100nF',      'Πυκνωτής απόζευξης (decoupling) 50V',          'Παθητικό Στοιχείο'),
                                (5,  'CAP-100U-25V',  'Πυκνωτής Ηλεκτρολυτικός 100uF', 'Πυκνωτής εξομάλυνσης τροφοδοσίας 25V',          'Παθητικό Στοιχείο'),
                                (6,  'LED-RED-5MM',   'Δίοδος LED Κόκκινη 5mm',        'Τυπικό LED ένδειξης 2V / 20mA',                 'Ημιαγωγός / Ένδειξη'),
                                (7,  'BRD-830-PTS',   'Breadboard 830 Θέσεων',         'Πλακέτα δοκιμών χωρίς κόλληση',                 'Αναλώσιμο Πλακέτας'),
                                (8,  'JMP-MM-40P',    'Καλώδια Jumper M-M (Σετ 40)',   'Αγωγοί διασύνδεσης αρσενικό-αρσενικό 20cm',     'Αναλώσιμο Πλακέτας'),
                                (9,  'MCU-NANO-V3',   'Arduino Nano V3 (ATmega328P)',  'Αναπτυξιακή πλακέτα μικροελεγκτή USB-C',        'Μικροελεγκτής'),
                                (10, 'IC-NE555P',     'Χρονιστής NE555P DIP-8',        'Ολοκληρωμένο κύκλωμα παραγωγής παλμών',         'Ολοκληρωμένο Κύκλωμα');

-- Αποθέματα ανά αίθουσα (περιλαμβάνει και εγγραφές κάτω από το min_threshold)
INSERT INTO room_inventory (room_id, component_id, total_quantity, min_threshold) VALUES
                                                                                      (1, 1, 250, 50),
                                                                                      (1, 2, 180, 50),
                                                                                      (1, 4,  12, 30), -- Κάτω από το όριο
                                                                                      (1, 7,  25, 10),
                                                                                      (1, 9,  18,  8),
                                                                                      (2, 1, 300, 50),
                                                                                      (2, 3, 200, 50),
                                                                                      (2, 5,  40, 15),
                                                                                      (2, 6, 150, 40),
                                                                                      (2, 10,  5, 15), -- Κάτω από το όριο
                                                                                      (3, 7,  30, 10),
                                                                                      (3, 8,  45, 15),
                                                                                      (3, 9,  22, 10),
                                                                                      (6, 1, 1000, 100),
                                                                                      (6, 2, 1000, 100),
                                                                                      (6, 3, 1000, 100),
                                                                                      (6, 4,  500,  80),
                                                                                      (6, 5,  300,  50),
                                                                                      (6, 7,  120,  20),
                                                                                      (6, 9,   80,  15),
                                                                                      (6, 10, 150,  25);

-- Ενδεικτικές Αρχικές Αιτήσεις (ενεργοποιούν αυτόματα το trg_audit_report_request)
INSERT INTO report_request (report_id, requester_id, recipient_id, source_room_id, target_room_id, action_type, content, status)
    OVERRIDING SYSTEM VALUE VALUES
                                (1, 3, 8, 6, 1,    'INTER_ROOM_SUPPLY',   'Αίτημα παροχής πυκνωτών και αντιστάσεων για το εργαστήριο E-201', 'PENDING'),
                                (2, 4, 1, NULL, 2, 'UNIVERSITY_SHORTAGE', 'Έλλειψη ολοκληρωμένων NE555P στο E-202',                           'PENDING'),
                                (3, 2, 1, NULL, 6, 'RECEIPT',             'Παραλαβή νέας παρτίδας Arduino Nano στην κεντρική αποθήκη',       'PENDING'),
                                (4, 5, 1, 3, NULL, 'RESERVATION',         'Δέσμευση 10 πλακετών Breadboard για την εργαστηριακή εξέταση',   'PENDING');

INSERT INTO request_item (report_id, component_id, quantity) VALUES
                                                                 (1, 4, 40),
                                                                 (1, 1, 50),
                                                                 (2, 10, 25),
                                                                 (3, 9, 30),
                                                                 (4, 7, 10);

-- Συγχρονισμός των PostgreSQL IDENTITY sequences μετά τα χειροκίνητα IDs
SELECT setval(pg_get_serial_sequence('campus', 'campus_id'),             COALESCE((SELECT MAX(campus_id)    FROM campus), 1));
SELECT setval(pg_get_serial_sequence('department', 'dept_id'),           COALESCE((SELECT MAX(dept_id)      FROM department), 1));
SELECT setval(pg_get_serial_sequence('app_user', 'user_id'),             COALESCE((SELECT MAX(user_id)      FROM app_user), 1));
SELECT setval(pg_get_serial_sequence('room', 'room_id'),                 COALESCE((SELECT MAX(room_id)      FROM room), 1));
SELECT setval(pg_get_serial_sequence('component', 'component_id'),       COALESCE((SELECT MAX(component_id) FROM component), 1));
SELECT setval(pg_get_serial_sequence('report_request', 'report_id'),     COALESCE((SELECT MAX(report_id)    FROM report_request), 1));
SELECT setval(pg_get_serial_sequence('system_log', 'log_id'),            COALESCE((SELECT MAX(log_id)       FROM system_log), 1));