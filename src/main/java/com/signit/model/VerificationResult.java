package com.signit.model;

import java.time.Instant;

/**
 * Detailed cryptographic verification outcome for a signed document package.
 */
public class VerificationResult {
    private final boolean valid;
    private final boolean hashMatches;
    private final boolean signatureValid;
    private final String computedHash;
    private final String expectedHash;
    private final SignedPackageManifest manifest;
    private final String keyFingerprintUsed;
    private final String message;
    private final Instant verifiedAt;

    public VerificationResult(boolean valid, boolean hashMatches, boolean signatureValid,
                              String computedHash, String expectedHash,
                              SignedPackageManifest manifest, String keyFingerprintUsed,
                              String message, Instant verifiedAt) {
        this.valid = valid;
        this.hashMatches = hashMatches;
        this.signatureValid = signatureValid;
        this.computedHash = computedHash;
        this.expectedHash = expectedHash;
        this.manifest = manifest;
        this.keyFingerprintUsed = keyFingerprintUsed;
        this.message = message;
        this.verifiedAt = verifiedAt;
    }

    public boolean isValid() {
        return valid;
    }

    public boolean isHashMatches() {
        return hashMatches;
    }

    public boolean isSignatureValid() {
        return signatureValid;
    }

    public String getComputedHash() {
        return computedHash;
    }

    public String getExpectedHash() {
        return expectedHash;
    }

    public SignedPackageManifest getManifest() {
        return manifest;
    }

    public String getKeyFingerprintUsed() {
        return keyFingerprintUsed;
    }

    public String getMessage() {
        return message;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }
}
