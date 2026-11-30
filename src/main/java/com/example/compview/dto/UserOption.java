package com.example.compview.dto;

/** Επιλογή χρήστη σε ComboBox κρατώντας το {@code user_id} (π.χ. φίλτρο actor στο audit log). */
public record UserOption(Integer userId, String displayName) {

    @Override
    public String toString() {
        return displayName;
    }
}
