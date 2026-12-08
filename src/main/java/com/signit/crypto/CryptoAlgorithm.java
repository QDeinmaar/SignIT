package com.signit.crypto;

import java.io.IOException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;

/**
 * Abstraction for cryptographic digital signature algorithms.
 */
public interface CryptoAlgorithm {

    /**
     * Returns the human-readable algorithm identifier (e.g., "RSASSA-PSS (SHA-256)").
     */
    String getAlgorithmName();

    /**
     * Computes a cryptographic digest (SHA-256 hex) of the given file.
     */
    String hashFile(Path filePath) throws IOException, GeneralSecurityException;

    /**
     * Signs a file using the provided private key and returns raw signature bytes.
     */
    byte[] signFile(Path filePath, PrivateKey privateKey) throws IOException, GeneralSecurityException;

    /**
     * Verifies a file's raw signature bytes against the provided public key.
     */
    boolean verifyFile(Path filePath, byte[] signatureBytes, PublicKey publicKey)
            throws IOException, GeneralSecurityException;

    /**
     * Verifies in-memory document bytes against raw signature bytes and a public key.
     */
    boolean verifyBytes(byte[] data, byte[] signatureBytes, PublicKey publicKey)
            throws GeneralSecurityException;
}
