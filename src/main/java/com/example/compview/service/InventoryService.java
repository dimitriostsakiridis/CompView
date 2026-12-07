package com.example.compview.service;

import com.example.compview.dto.InventoryFilter;
import com.example.compview.dto.InventoryStats;
import com.example.compview.dto.Page;
import com.example.compview.model.Component;
import com.example.compview.model.Room;
import com.example.compview.model.RoomInventory;
import com.example.compview.model.RoomInventoryId;
import com.example.compview.model.UserRole;
import com.example.compview.util.AppException;
import com.example.compview.util.HibernateUtil;
import com.example.compview.util.Hql;
import com.example.compview.util.Queries;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;

import java.util.List;

/**
 * Απόθεμα αιθουσών: αναζήτηση, CRUD και ασφαλείς αλλαγές ποσότητας.
 *
 * <p>Reserve και destruction γίνονται με REPEATABLE_READ και PESSIMISTIC_WRITE,
 * ώστε δύο χρήστες να μη χάσουν update ή κάνουν double booking.</p>
 *
 * <p>Οι μέθοδοι που αλλάζουν απόθεμα επιτρέπονται μόνο σε ADMIN/LAB_MANAGER.
 * Οι PROFESSOR βλέπουν το απόθεμα και κινούν ποσότητες μέσω αιτημάτων.</p>
 */
public class InventoryService {

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    /**
     * Query #1 των δυναμικών αναζητήσεων: διαθεσιμότητα ανά αίθουσα, κατηγορία και
     * «χαμηλό απόθεμα».
     */
    public Page<RoomInventory> search(InventoryFilter filter) {
        String like = ComponentService.normalizeLike(filter.text());
        int page = Math.max(0, filter.page());

        return HibernateUtil.read(session -> {
            Hql where = new Hql("");
            where.andIf(filter.roomId(), "r.roomId = :roomId", "roomId");
            where.andIf(filter.category(), "c.componentType = :category", "category");
            where.andIf(like, "(lower(c.name) like :like or lower(c.componentCode) like :like)", "like");
            if (filter.lowStockOnly()) {
                where.and("ri.totalQuantity < ri.minThreshold");
            }

            long total = Queries.count(session,
                    "select count(ri) from RoomInventory ri "
                            + "join ri.room r join ri.component c where 1=1",
                    where);
            List<RoomInventory> rows = Queries.list(session,
                    "select ri from RoomInventory ri "
                            + "join fetch ri.room r join fetch ri.component c where 1=1",
                    RoomInventory.class, where, "r.roomCode, c.componentCode",
                    page * filter.pageSize(), filter.pageSize());
            return new Page<>(rows, total, page, filter.pageSize());
        });
    }

    /** Δείκτες της σελίδας (τύποι, μονάδες, χαμηλό απόθεμα, εξαντλημένα). */
    public InventoryStats stats(Integer roomId) {
        Hql where = new Hql("");
        where.andIf(roomId, "ri.room.roomId = :roomId", "roomId");

        return HibernateUtil.read(session -> {
            List<Object[]> rows = Queries.rows(session,
                    "select count(distinct ri.component.componentId), "
                            + "coalesce(sum(ri.totalQuantity), 0), "
                            + "coalesce(sum(case when ri.totalQuantity < ri.minThreshold then 1 else 0 end), 0), "
                            + "coalesce(sum(case when ri.totalQuantity = 0 then 1 else 0 end), 0) "
                            + "from RoomInventory ri where 1=1",
                    where, null, null, null);
            if (rows.isEmpty()) {
                return new InventoryStats(0L, 0L, 0L, 0L);
            }
            Object[] row = rows.get(0);
            return new InventoryStats(
                    Queries.asLong(row[0]),
                    Queries.asLong(row[1]),
                    Queries.asLong(row[2]),
                    Queries.asLong(row[3]));
        });
    }

    /** Γραμμές κάτω από το όριο (watchlist του Dashboard). */
    public List<RoomInventory> findLowStock(Integer roomId, int limit) {
        Hql where = new Hql("");
        where.andIf(roomId, "r.roomId = :roomId", "roomId");
        where.and("ri.totalQuantity < ri.minThreshold");

        return HibernateUtil.read(session -> Queries.list(session,
                "select ri from RoomInventory ri "
                        + "join fetch ri.room r join fetch ri.component c where 1=1",
                RoomInventory.class, where,
                "ri.totalQuantity asc, c.componentCode", 0, Math.max(1, limit)));
    }

    public RoomInventory find(Integer roomId, Integer componentId) {
        if (roomId == null || componentId == null) {
            return null;
        }
        Hql where = new Hql("");
        where.and("r.roomId = :roomId", "roomId", roomId);
        where.and("c.componentId = :componentId", "componentId", componentId);

        return HibernateUtil.read(session -> Queries.first(session,
                "select ri from RoomInventory ri "
                        + "join fetch ri.room r join fetch ri.component c where 1=1",
                RoomInventory.class, where));
    }

    public int availableInRoom(Integer roomId, Integer componentId) {
        RoomInventory inventory = find(roomId, componentId);
        if (inventory == null || inventory.getTotalQuantity() == null) {
            return 0;
        }
        return inventory.getTotalQuantity();
    }

    /** Διαθεσιμότητα πολλών εξαρτημάτων με ένα query (όχι N+1). */
    public java.util.Map<Integer, Integer> availableFor(Integer roomId, List<Integer> componentIds) {
        if (roomId == null || componentIds == null || componentIds.isEmpty()) {
            return java.util.Map.of();
        }
        return HibernateUtil.read(session -> readAvailability(session, roomId, componentIds));
    }

    /**
     * Ίδια διαθεσιμότητα αλλά μέσα σε session που υπάρχει ήδη. Το χρησιμοποιεί το
     * describeSourceStock για να μη ανοίγει δεύτερο session.
     */
    public static java.util.Map<Integer, Integer> readAvailability(Session session,
                                                                  Integer roomId,
                                                                  List<Integer> componentIds) {
        if (session == null || roomId == null || componentIds == null || componentIds.isEmpty()) {
            return java.util.Map.of();
        }
        Hql where = new Hql("");
        where.and("r.roomId = :roomId", "roomId", roomId);
        where.and("c.componentId in :componentIds", "componentIds", componentIds);

        List<Object[]> rows = Queries.rows(session,
                "select c.componentId, ri.totalQuantity "
                        + "from RoomInventory ri join ri.room r join ri.component c where 1=1",
                where, null, null, null);
        java.util.Map<Integer, Integer> available = new java.util.HashMap<>();
        for (Object[] row : rows) {
            available.put((Integer) row[0], Queries.asInt(row[1]));
        }
        return available;
    }

    // ------------------------------------------------------------------
    // Αλλαγές αποθέματος με κλείδωμα (REPEATABLE_READ + PESSIMISTIC_WRITE)
    // ------------------------------------------------------------------

    /**
     * Κλειδώνει τη γραμμή του room_inventory με SELECT ... FOR UPDATE.
     * Χρησιμοποιεί find με PESSIMISTIC_WRITE για να κλειδώσει μόνο αυτή τη γραμμή.
     */
    public static RoomInventory lockInventory(Session session, int roomId, int componentId) {
        RoomInventory inventory = session.find(RoomInventory.class,
                new RoomInventoryId(roomId, componentId),
                LockModeType.PESSIMISTIC_WRITE);
        if (inventory == null) {
            throw new AppException("Δεν υπάρχει καταχώριση αποθέματος για το εξάρτημα στην αίθουσα.");
        }
        return inventory;
    }

    /**
     * Δεσμεύει μονάδες από το απόθεμα μίας αίθουσας και επιστρέφει το νέο υπόλοιπο.
     *
     * <p>Ολόκληρη η ανάγνωση-έλεγχος-εγγραφή γίνεται μέσα στην ίδια συναλλαγή με
     * κλειδωμένη γραμμή. Αν το απόθεμα δεν επαρκεί γίνεται rollback και δεν αλλάζει
     * τίποτα.</p>
     */
    public int reserve(int roomId, int componentId, int units) {
        requireStockManager("δεσμεύσετε απόθεμα");
        requireOwnRoom(roomId, "δεσμεύσετε απόθεμα");
        requirePositive(units);
        return HibernateUtil.withRepeatableRead(session -> {
            RoomInventory inventory = lockInventory(session, roomId, componentId);
            int available = inventory.getTotalQuantity() == null ? 0 : inventory.getTotalQuantity();
            if (available < units) {
                throw new AppException("Ανεπαρκές απόθεμα: διαθέσιμα " + available
                        + ", ζητήθηκαν " + units + ".");
            }
            inventory.setTotalQuantity(available - units);
            session.flush();
            return inventory.getTotalQuantity();
        });
    }

    /** Καταγράφει καταστροφή μονάδων (ίδιο κλείδωμα/isolation με τη δέσμευση). */
    public int recordDestruction(int roomId, int componentId, int units) {
        requireStockManager("καταγράψετε καταστροφή αποθέματος");
        requireOwnRoom(roomId, "καταγράψετε καταστροφή αποθέματος");
        requirePositive(units);
        return HibernateUtil.withRepeatableRead(session -> {
            RoomInventory inventory = lockInventory(session, roomId, componentId);
            int available = inventory.getTotalQuantity() == null ? 0 : inventory.getTotalQuantity();
            if (available < units) {
                throw new AppException("Δεν μπορούν να καταστραφούν " + units + " μονάδες: το απόθεμα είναι "
                        + available + ".");
            }
            inventory.setTotalQuantity(available - units);
            session.flush();
            return inventory.getTotalQuantity();
        });
    }

    // ------------------------------------------------------------------
    // Stored procedure: request supply
    // ------------------------------------------------------------------

    /**
     * «Request Supply»: καλεί {@code CALL check_and_create_shortage(:roomId, :componentId)}.
     * Μόνο ADMIN και LAB_MANAGER μπορούν να ζητήσουν παροχή υλικού.
     *
     * @return μήνυμα για το UI που εξηγεί τι έγινε
     */
    public String requestSupply(int roomId, int componentId) {
        SessionContext.requireAnyRole("ζητήσετε παροχή υλικού",
                UserRole.ADMIN, UserRole.LAB_MANAGER);
        requireOwnRoom(roomId, "ζητήσετε παροχή υλικού");
        return HibernateUtil.write(session -> {
            RoomInventory inventory = session.find(RoomInventory.class,
                    new RoomInventoryId(roomId, componentId));
            if (inventory == null) {
                throw new AppException("Δεν υπάρχει καταχώριση αποθέματος για το εξάρτημα στην αίθουσα.");
            }
            int quantity = inventory.getTotalQuantity() == null ? 0 : inventory.getTotalQuantity();
            int threshold = inventory.getMinThreshold() == null ? 0 : inventory.getMinThreshold();

            long openBefore = countOpenShortages(session, roomId, componentId);
            StoredProcedures.checkAndCreateShortage(session, roomId, componentId);
            long openAfter = countOpenShortages(session, roomId, componentId);

            if (quantity >= threshold) {
                return "Το απόθεμα είναι επαρκές (" + quantity + " ≥ " + threshold
                        + "), οπότε δεν δημιουργήθηκε αίτημα έλλειψης.";
            }
            if (openAfter > openBefore) {
                return "Δημιουργήθηκε αίτημα έλλειψης (UNIVERSITY_SHORTAGE) για "
                        + (threshold - quantity) + " μονάδες.";
            }
            return "Υπάρχει ήδη ανοιχτό αίτημα έλλειψης για αυτό το εξάρτημα και την αίθουσα.";
        });
    }

    // ------------------------------------------------------------------
    // CRUD
    // ------------------------------------------------------------------

    public void create(int roomId, int componentId, int totalQuantity, int minThreshold) {
        requireStockManager("δημιουργήσετε καταχώριση αποθέματος");
        requireOwnRoom(roomId, "δημιουργήσετε καταχώριση αποθέματος");
        requireNonNegative(totalQuantity, "Η ποσότητα δεν μπορεί να είναι αρνητική.");
        requireNonNegative(minThreshold, "Το όριο δεν μπορεί να είναι αρνητικό.");

        HibernateUtil.runWrite(session -> {
            RoomInventory existing = session.find(RoomInventory.class,
                    new RoomInventoryId(roomId, componentId));
            if (existing != null) {
                throw new AppException("Υπάρχει ήδη καταχώριση αποθέματος για το εξάρτημα σε αυτή την αίθουσα.");
            }
            Room room = session.find(Room.class, roomId);
            Component component = session.find(Component.class, componentId);
            if (room == null || component == null) {
                throw new AppException("Η αίθουσα ή το εξάρτημα δεν βρέθηκαν.");
            }
            RoomInventory inventory = new RoomInventory(room, component);
            inventory.setTotalQuantity(totalQuantity);
            inventory.setMinThreshold(minThreshold);
            // Το RoomInventory έχει assigned composite PK (@MapsId), οπότε το merge
            // είναι ασφαλές για νέα εγγραφή (ελέγχθηκε ήδη ότι δεν υπάρχει).
            session.merge(inventory);
        });
    }

    public void update(int roomId, int componentId, int totalQuantity, int minThreshold) {
        requireStockManager("επεξεργαστείτε καταχώριση αποθέματος");
        requireOwnRoom(roomId, "επεξεργαστείτε καταχώριση αποθέματος");
        requireNonNegative(totalQuantity, "Η ποσότητα δεν μπορεί να είναι αρνητική.");
        requireNonNegative(minThreshold, "Το όριο δεν μπορεί να είναι αρνητικό.");

        HibernateUtil.runWrite(session -> {
            RoomInventory inventory = session.find(RoomInventory.class,
                    new RoomInventoryId(roomId, componentId));
            if (inventory == null) {
                throw new AppException("Η καταχώριση αποθέματος δεν βρέθηκε.");
            }
            inventory.setTotalQuantity(totalQuantity);
            inventory.setMinThreshold(minThreshold);
            session.flush();
        });
    }

    public void delete(int roomId, int componentId) {
        requireStockManager("διαγράψετε καταχώριση αποθέματος");
        requireOwnRoom(roomId, "διαγράψετε καταχώριση αποθέματος");
        HibernateUtil.runWrite(session -> {
            RoomInventory inventory = session.find(RoomInventory.class,
                    new RoomInventoryId(roomId, componentId));
            if (inventory == null) {
                throw new AppException("Η καταχώριση αποθέματος δεν βρέθηκε.");
            }
            session.remove(inventory);
        });
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private long countOpenShortages(Session session, int roomId, int componentId) {
        Hql where = new Hql("");
        where.and("rr.actionType = :actionType", "actionType",
                com.example.compview.model.ActionType.UNIVERSITY_SHORTAGE);
        where.and("rr.status = :status", "status",
                com.example.compview.model.RequestStatus.PENDING);
        where.and("rr.targetRoom.roomId = :roomId", "roomId", roomId);
        where.and("ri.component.componentId = :componentId", "componentId", componentId);
        return Queries.count(session,
                "select count(rr) from ReportRequest rr join rr.items ri where 1=1", where);
    }

    private static void requirePositive(int value) {
        if (value <= 0) {
            throw new AppException("Η ποσότητα πρέπει να είναι θετική.");
        }
    }

    /**
     * Έλεγχος για αλλαγές αποθέματος: μόνο ADMIN ή LAB_MANAGER. Πετάει
     * AppException πριν ανοίξει συναλλαγή.
     */
    private static void requireStockManager(String action) {
        SessionContext.requireAnyRole(action, UserRole.ADMIN, UserRole.LAB_MANAGER);
    }

    /** Ο LAB_MANAGER επιτρέπεται να αλλάξει μόνο τη δική του αίθουσα. */
    private static void requireOwnRoom(int roomId, String action) {
        if (!SessionContext.isLabManager()) {
            return;
        }
        Integer ownRoomId = SessionContext.getRoomId();
        if (ownRoomId == null || !ownRoomId.equals(roomId)) {
            throw new AppException("Μπορείτε να " + action + " μόνο για την αίθουσα σας.");
        }
    }

    private static void requireNonNegative(int value, String message) {
        if (value < 0) {
            throw new AppException(message);
        }
    }
}
