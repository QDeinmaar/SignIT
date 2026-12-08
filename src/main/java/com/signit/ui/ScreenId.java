package com.signit.ui;

/**
 * Identifiers for the 6 main screens of SignIt.
 */
public enum ScreenId {
    DASHBOARD("Dashboard"),
    SIGN_DOCUMENT("Sign Document"),
    VERIFY_DOCUMENT("Verify Document"),
    KEY_MANAGEMENT("Key Management"),
    HISTORY("History"),
    BATCH_PROCESSING("Batch Processing");

    private final String title;

    ScreenId(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
