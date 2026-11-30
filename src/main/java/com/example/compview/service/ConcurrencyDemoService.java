package com.example.compview.service;

import com.example.compview.dto.ConcurrencyDemoResult;
import com.example.compview.dto.ConcurrencyDemoResult.Attempt;
import com.example.compview.dto.ConcurrencyDemoResult.Outcome;
import com.example.compview.model.RoomInventory;
import com.example.compview.util.AppException;
import com.example.compview.util.ErrorTranslator;
import com.example.compview.util.HibernateUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/**
 * Ζωντανή επίδειξη του κλειδώματος: δύο threads δεσμεύουν ταυτόχρονα μονάδες από
 * το <b>ίδιο</b> {@code room_inventory} row.
 *
 * <p>Κάθε thread ανοίγει δική του συναλλαγή {@code REPEATABLE READ}, κλειδώνει τη
 * γραμμή με {@code PESSIMISTIC_WRITE} και κρατά το κλείδωμα για λίγα ms (τεχνητή
 * καθυστέρηση), ώστε να φανεί ότι το δεύτερο thread μπλοκάρει. Ανάλογα με το
 * timing, το δεύτερο είτε περιμένει και διαβάζει το ενημερωμένο απόθεμα, είτε
 * λαμβάνει PostgreSQL {@code 40001} (serialization failure) και κάνει rollback.
 * Και στις δύο περιπτώσεις δεν χάνεται update.</p>
 *
 * <p>Μετά την επίδειξη το αρχικό απόθεμα επαναφέρεται (compensating update), ώστε το
 * πείραμα να μην αλλάζει τα δεδομένα της εφαρμογής.</p>
 */
public class ConcurrencyDemoService {

    private final InventoryService inventoryService = new InventoryService();

    /**
     * @param holdMillis πόσο κρατά το lock το πρώτο thread (ms)
     * @param log        δέκτης μηνυμάτων προόδου (καλείται από τα worker threads)
     */
    public ConcurrencyDemoResult run(int roomId, int componentId, int units,
                                     long holdMillis, Consumer<String> log) {
        Consumer<String> sink = log == null ? message -> { } : log;
        if (units <= 0) {
            throw new AppException("Η ποσότητα της δοκιμής πρέπει να είναι θετική.");
        }
        int initial = inventoryService.availableInRoom(roomId, componentId);
        if (initial <= 0) {
            throw new AppException("Το επιλεγμένο απόθεμα είναι 0 — επιλέξτε εξάρτημα με απόθεμα.");
        }
        sink.accept("Αρχικό απόθεμα: " + initial + " μονάδες (αίθουσα " + roomId
                + ", εξάρτημα " + componentId + ").");
        sink.accept("Δύο συναλλαγές REPEATABLE READ θα ζητήσουν PESSIMISTIC_WRITE στην ίδια γραμμή.");

        ExecutorService executor = Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true);
            return thread;
        });
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Attempt> first = executor.submit(
                    () -> attempt("Thread A", roomId, componentId, units, 0L, holdMillis, start, sink));
            Future<Attempt> second = executor.submit(
                    () -> attempt("Thread B", roomId, componentId, units, 120L, holdMillis, start, sink));
            start.countDown();

            List<Attempt> attempts = new ArrayList<>(2);
            attempts.add(await(first, "Thread A", sink));
            attempts.add(await(second, "Thread B", sink));

            int finalQuantity = inventoryService.availableInRoom(roomId, componentId);
            boolean restored = false;
            if (finalQuantity != initial) {
                restore(roomId, componentId, initial - finalQuantity);
                restored = true;
                sink.accept("Επαναφορά αρχικού αποθέματος: " + finalQuantity + " → " + initial + ".");
            }
            return new ConcurrencyDemoResult(initial, finalQuantity, restored, attempts);
        } finally {
            executor.shutdownNow();
        }
    }

    // ------------------------------------------------------------------

    private Attempt attempt(String name, int roomId, int componentId, int units,
                            long delayMillis, long holdMillis,
                            CountDownLatch start, Consumer<String> log) {
        try {
            start.await();
            if (delayMillis > 0) {
                Thread.sleep(delayMillis);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return new Attempt(name, Outcome.FAILED, -1, -1, "Η δοκιμή διακόπηκε.");
        }

        log.accept(name + ": αρχίζει συναλλαγή (REPEATABLE READ) και ζητά lock...");
        long startedAt = System.currentTimeMillis();
        try {
            Attempt result = HibernateUtil.withRepeatableRead(session -> {
                RoomInventory inventory = InventoryService.lockInventory(session, roomId, componentId);
                long waited = System.currentTimeMillis() - startedAt;
                int before = inventory.getTotalQuantity() == null ? 0 : inventory.getTotalQuantity();
                log.accept(name + ": απέκτησε το lock σε " + waited + " ms (απόθεμα " + before + ").");

                if (before < units) {
                    throw new AppException("Ανεπαρκές απόθεμα: " + before + " < " + units + ".");
                }

                // Τεχνητή καθυστέρηση μέσα στη συναλλαγή: κρατά το lock ώστε να φανεί
                // η αναμονή του άλλου thread.
                pause(holdMillis);

                inventory.setTotalQuantity(before - units);
                session.flush();
                return new Attempt(name, Outcome.COMMITTED, before, before - units,
                        "Δέσμευση " + units + " μονάδων μετά από αναμονή " + waited + " ms.");
            });
            log.accept(name + ": COMMIT — νέο απόθεμα " + result.quantityAfter() + ".");
            return result;
        } catch (RuntimeException error) {
            String message = ErrorTranslator.toUserMessage(error);
            log.accept(name + ": ROLLBACK — " + message);
            return new Attempt(name, Outcome.ROLLED_BACK, -1, -1, message);
        }
    }

    private Attempt await(Future<Attempt> future, String name, Consumer<String> log) {
        try {
            return future.get(60, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return new Attempt(name, Outcome.FAILED, -1, -1, "Η δοκιμή διακόπηκε.");
        } catch (ExecutionException failure) {
            String message = ErrorTranslator.toUserMessage(failure.getCause());
            log.accept(name + ": ΣΦΑΛΜΑ — " + message);
            return new Attempt(name, Outcome.FAILED, -1, -1, message);
        } catch (TimeoutException timeout) {
            return new Attempt(name, Outcome.FAILED, -1, -1,
                    "Το κλείδωμα δεν ολοκληρώθηκε εγκαίρως (60s).");
        }
    }

    private void restore(int roomId, int componentId, int delta) {
        HibernateUtil.withRepeatableRead(session -> {
            RoomInventory inventory = InventoryService.lockInventory(session, roomId, componentId);
            int current = inventory.getTotalQuantity() == null ? 0 : inventory.getTotalQuantity();
            inventory.setTotalQuantity(current + delta);
            session.flush();
            return null;
        });
    }

    private static void pause(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AppException("Η δοκιμή διακόπηκε.");
        }
    }
}
