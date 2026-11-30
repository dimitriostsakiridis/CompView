package com.example.compview.util;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Κεντρικό σημείο αρχικοποίησης του Hibernate ({@code SessionFactory}) και βοηθοί
 * συναλλαγών.
 *
 * <p>Το {@code SessionFactory} δημιουργείται μία φορά, lazily, από το
 * {@code hibernate.cfg.xml} του classpath και κλείνει σε shutdown hook.</p>
 *
 * <p>Όλες οι μέθοδοι μεταφράζουν τυχόν σφάλμα βάσης σε {@link AppException} μέσω του
 * {@link ErrorTranslator}, ώστε οι controllers να μην βλέπουν ποτέ raw εξαιρέσεις.</p>
 */
public final class HibernateUtil {

    /**
     * PostgreSQL: αλλαγή isolation για την <b>τρέχουσα</b> συναλλαγή. Πρέπει να είναι
     * η πρώτη εντολή της συναλλαγής (πριν από SELECT/INSERT/UPDATE/DELETE).
     */
    private static final String SET_REPEATABLE_READ =
            "SET TRANSACTION ISOLATION LEVEL REPEATABLE READ";

    private static final Object LOCK = new Object();

    private static volatile SessionFactory sessionFactory;
    private static volatile String startupError;

    private HibernateUtil() {
    }

    // ------------------------------------------------------------------
    // SessionFactory
    // ------------------------------------------------------------------

    public static SessionFactory getSessionFactory() {
        SessionFactory local = sessionFactory;
        if (local != null) {
            return local;
        }
        synchronized (LOCK) {
            if (sessionFactory == null) {
                try {
                    SessionFactory built = new Configuration().configure().buildSessionFactory();
                    Runtime.getRuntime().addShutdownHook(
                            new Thread(HibernateUtil::shutdown, "compview-hibernate-shutdown"));
                    sessionFactory = built;
                    startupError = null;
                } catch (RuntimeException | LinkageError error) {
                    startupError = ErrorTranslator.toUserMessage(error);
                    throw ErrorTranslator.translate(error);
                }
            }
            return sessionFactory;
        }
    }

    /** {@code true} όταν το {@code SessionFactory} μπορεί να αρχικοποιηθεί. */
    public static boolean isAvailable() {
        try {
            getSessionFactory();
            return true;
        } catch (RuntimeException error) {
            return false;
        }
    }

    /** Το φιλικό μήνυμα του τελευταίου αποτυχημένου initialization (ή {@code null}). */
    public static String getStartupError() {
        return startupError;
    }

    public static Session openSession() {
        return getSessionFactory().openSession();
    }

    public static void shutdown() {
        SessionFactory local = sessionFactory;
        sessionFactory = null;
        if (local != null) {
            try {
                local.close();
            } catch (RuntimeException ignored) {
                // το shutdown δεν πρέπει να πετάξει
            }
        }
    }

    // ------------------------------------------------------------------
    // Transaction templates
    // ------------------------------------------------------------------

    /**
     * Εργασία ανάγνωσης σε μία συναλλαγή (commit στο τέλος, rollback σε σφάλμα).
     *
     * <p>Η συναλλαγή χρησιμοποιείται και για reads ώστε η σύνδεση να δεσμεύεται και
     * να επιστρέφεται σωστά (το {@code hibernate.connection.autocommit} είναι
     * {@code false}), χωρίς ανοιχτές implicit συναλλαγές στην PostgreSQL.</p>
     */
    public static <T> T read(Function<Session, T> work) {
        Session session = null;
        Transaction transaction = null;
        try {
            session = openSession();
            transaction = session.beginTransaction();
            T result = work.apply(session);
            transaction.commit();
            return result;
        } catch (RuntimeException error) {
            rollbackQuietly(transaction);
            throw ErrorTranslator.translate(error);
        } finally {
            closeQuietly(session);
        }
    }

    /** Εργασία σε μία συναλλαγή (commit ή rollback). */
    public static <T> T write(Function<Session, T> work) {
        Session session = null;
        Transaction transaction = null;
        try {
            session = openSession();
            transaction = session.beginTransaction();
            T result = work.apply(session);
            transaction.commit();
            return result;
        } catch (RuntimeException error) {
            rollbackQuietly(transaction);
            throw ErrorTranslator.translate(error);
        } finally {
            closeQuietly(session);
        }
    }

    public static void runWrite(Consumer<Session> work) {
        write(session -> {
            work.accept(session);
            return null;
        });
    }

    /**
     * Συναλλαγή με isolation level {@code REPEATABLE_READ}.
     *
     * <p>Χρησιμοποιείται στη δέσμευση/έγκριση αποθέματος μαζί με
     * {@code LockModeType.PESSIMISTIC_WRITE}, ώστε δύο ταυτόχρονοι χρήστες να μην
     * μπορούν να προκαλέσουν <i>lost update</i> ή <i>double booking</i>: ο δεύτερος
     * είτε περιμένει το κλείδωμα και βλέπει το ενημερωμένο απόθεμα, είτε λαμβάνει
     * serialization failure ({@code 40001}) και η συναλλαγή του γίνεται rollback.</p>
     */
    public static <T> T withRepeatableRead(Function<Session, T> work) {
        Session session = null;
        Transaction transaction = null;
        try {
            session = openSession();
            transaction = session.beginTransaction();
            enableRepeatableRead(session);
            T result = work.apply(session);
            transaction.commit();
            return result;
        } catch (RuntimeException error) {
            rollbackQuietly(transaction);
            throw ErrorTranslator.translate(error);
        } finally {
            closeQuietly(session);
        }
    }

    /**
     * Θέτει {@code REPEATABLE READ} για την τρέχουσα συναλλαγή του session.
     *
     * <p>Η {@code SET TRANSACTION} δεν είναι HQL, δεν αναφέρεται σε πίνακες/στήλες και
     * είναι ο μόνος τρόπος να αλλάξει isolation ανά συναλλαγή στην PostgreSQL.
     * Καλείται πάντα αμέσως μετά το {@code beginTransaction()}.</p>
     */
    public static void enableRepeatableRead(Session session) {
        session.createNativeQuery(SET_REPEATABLE_READ).executeUpdate();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static void rollbackQuietly(Transaction transaction) {
        if (transaction == null || !transaction.isActive()) {
            return;
        }
        try {
            transaction.rollback();
        } catch (RuntimeException ignored) {
            // το αρχικό σφάλμα είναι πιο σημαντικό
        }
    }

    private static void closeQuietly(Session session) {
        if (session == null) {
            return;
        }
        try {
            session.close();
        } catch (RuntimeException ignored) {
            // αγνοείται
        }
    }
}
