package com.signit.crypto;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Objects;

/**
 * Abstract base class providing shared streaming SHA-256 hashing, signature streaming,
 * and key validation for concrete {@link CryptoAlgorithm} implementations.
 */
public abstract class AbstractCryptoSigner implements CryptoAlgorithm {

    private static final int BUFFER_SIZE = 8192;

    protected abstract Signature createSignatureInstance() throws GeneralSecurityException;

    @Override
    public String hashFile(Path filePath) throws IOException, GeneralSecurityException {
        Objects.requireNonNull(filePath, "filePath must not be null");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream in = Files.newInputStream(filePath)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        return toHex(digest.digest());
    }

    public String hashBytes(byte[] data) throws GeneralSecurityException {
        Objects.requireNonNull(data, "data must not be null");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return toHex(digest.digest(data));
    }

    @Override
    public byte[] signFile(Path filePath, PrivateKey privateKey) throws IOException, GeneralSecurityException {
        Objects.requireNonNull(filePath, "filePath must not be null");
        Objects.requireNonNull(privateKey, "privateKey must not be null");

        Signature signature = createSignatureInstance();
        signature.initSign(privateKey);
        streamFileIntoSignature(filePath, signature);
        return signature.sign();
    }

    @Override
    public boolean verifyFile(Path filePath, byte[] signatureBytes, PublicKey publicKey)
            throws IOException, GeneralSecurityException {
        Objects.requireNonNull(filePath, "filePath must not be null");
        Objects.requireNonNull(signatureBytes, "signatureBytes must not be null");
        Objects.requireNonNull(publicKey, "publicKey must not be null");

        Signature signature = createSignatureInstance();
        signature.initVerify(publicKey);
        streamFileIntoSignature(filePath, signature);
        return signature.verify(signatureBytes);
    }

    @Override
    public boolean verifyBytes(byte[] data, byte[] signatureBytes, PublicKey publicKey)
            throws GeneralSecurityException {
        Objects.requireNonNull(data, "data must not be null");
        Objects.requireNonNull(signatureBytes, "signatureBytes must not be null");
        Objects.requireNonNull(publicKey, "publicKey must not be null");

        Signature signature = createSignatureInstance();
        signature.initVerify(publicKey);
        signature.update(data);
        return signature.verify(signatureBytes);
    }

    private void streamFileIntoSignature(Path filePath, Signature signature)
            throws IOException, GeneralSecurityException {
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream in = Files.newInputStream(filePath)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                signature.update(buffer, 0, read);
            }
        }
    }

    public static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
