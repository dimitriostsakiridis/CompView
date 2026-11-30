package com.example.compview.util;

/**
 * Υλοποιείται από controllers που δέχονται «payload» όταν φορτώνονται μέσω
 * {@link Navigation} (π.χ. ένα {@code Integer roomId} για προ-φιλτράρισμα).
 */
public interface PayloadAware {

    void onPayload(Object payload);
}
