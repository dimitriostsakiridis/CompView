package com.example.compview.util;

/**
 * Σημείο σύνδεσης για cross-view navigation χωρίς να γνωρίζει το ένα view το άλλο.
 *
 * <p>Ο {@code MainLayoutController} εγγράφεται ως {@link Handler} στο
 * {@code initialize()} του· τα υπόλοιπα views καλούν
 * {@link #go(NavTarget, Object)} (π.χ. «άνοιξε τα αποθέματα της αίθουσας 3»).</p>
 */
public final class Navigation {

    /** Χειριστής πλοήγησης (το {@code MainLayoutController}). */
    public interface Handler {
        void navigate(NavTarget target, Object payload);
    }

    private static volatile Handler handler;

    private Navigation() {
    }

    public static void register(Handler newHandler) {
        handler = newHandler;
    }

    public static void unregister(Handler oldHandler) {
        if (handler == oldHandler) {
            handler = null;
        }
    }

    public static boolean isAvailable() {
        return handler != null;
    }

    public static void go(NavTarget target) {
        go(target, null);
    }

    public static void go(NavTarget target, Object payload) {
        Handler current = handler;
        if (current == null) {
            System.err.println("[Navigation] Δεν υπάρχει εγγεγραμμένος handler για " + target);
            return;
        }
        current.navigate(target, payload);
    }
}
