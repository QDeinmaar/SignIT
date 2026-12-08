package com.signit.model;

import java.time.Instant;

/**
 * Represents a stored RSA key pair (or imported public key) in the SignIt keystore.
 */
public class KeyRecord {
    private long id;
    private String alias;
    private String algorithm;
    private int keySize;
    private String fingerprint;
    private String publicKeyPem;
    private String encryptedPrivateKeyPem;
    private Instant createdAt;

    public KeyRecord() {
    }

    public KeyRecord(String alias, String algorithm, int keySize, String fingerprint,
                     String publicKeyPem, String encryptedPrivateKeyPem, Instant createdAt) {
        this.alias = alias;
        this.algorithm = algorithm;
        this.keySize = keySize;
        this.fingerprint = fingerprint;
        this.publicKeyPem = publicKeyPem;
        this.encryptedPrivateKeyPem = encryptedPrivateKeyPem;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getAlias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(String algorithm) {
        this.algorithm = algorithm;
    }

    public int getKeySize() {
        return keySize;
    }

    public void setKeySize(int keySize) {
        this.keySize = keySize;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        this.fingerprint = fingerprint;
    }

    public String getPublicKeyPem() {
        return publicKeyPem;
    }

    public void setPublicKeyPem(String publicKeyPem) {
        this.publicKeyPem = publicKeyPem;
    }

    public String getEncryptedPrivateKeyPem() {
        return encryptedPrivateKeyPem;
    }

    public void setEncryptedPrivateKeyPem(String encryptedPrivateKeyPem) {
        this.encryptedPrivateKeyPem = encryptedPrivateKeyPem;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public boolean hasPrivateKey() {
        return encryptedPrivateKeyPem != null && !encryptedPrivateKeyPem.isBlank();
    }

    public String getShortFingerprint() {
        if (fingerprint == null || fingerprint.length() <= 23) {
            return fingerprint;
        }
        return fingerprint.substring(0, 23) + "...";
    }

    @Override
    public String toString() {
        return alias + " (" + algorithm + "-" + keySize + ") [" + getShortFingerprint() + "]";
    }
}
