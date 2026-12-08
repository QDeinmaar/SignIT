package com.signit.crypto;

import com.signit.model.KeyRecord;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.interfaces.RSAKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;

/**
 * Manages RSA key pair generation, SHA-256 public key fingerprinting, PEM encoding/decoding,
 * and AES-256-GCM + PBKDF2WithHmacSHA256 encrypted private key protection.
 */
public class KeyManagerService {

    private static final String PUB_HEADER = "-----BEGIN PUBLIC KEY-----";
    private static final String PUB_FOOTER = "-----END PUBLIC KEY-----";
    private static final String PRIV_HEADER = "-----BEGIN PRIVATE KEY-----";
    private static final String PRIV_FOOTER = "-----END PRIVATE KEY-----";
    private static final String ENC_PRIV_HEADER = "-----BEGIN SIGNIT ENCRYPTED PRIVATE KEY-----";
    private static final String ENC_PRIV_FOOTER = "-----END SIGNIT ENCRYPTED PRIVATE KEY-----";

    private static final int PBKDF2_ITERATIONS = 100_000;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a new RSA key pair and returns a persisted-ready {@link KeyRecord}.
     */
    public KeyRecord generateRsaKeyPair(String alias, int keySize, char[] passphrase)
            throws GeneralSecurityException {
        Objects.requireNonNull(alias, "alias must not be null");
        if (alias.isBlank()) {
            throw new IllegalArgumentException("Key alias must not be blank.");
        }
        if (keySize != 2048 && keySize != 3072 && keySize != 4096) {
            throw new IllegalArgumentException("Supported RSA key sizes: 2048, 3072, 4096.");
        }
        if (passphrase == null || passphrase.length == 0) {
            throw new IllegalArgumentException("Passphrase is required to encrypt the private key.");
        }

        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(keySize, secureRandom);
        KeyPair pair = generator.generateKeyPair();

        String fingerprint = computeFingerprint(pair.getPublic());
        String publicPem = encodePublicKeyPem(pair.getPublic());
        String encryptedPrivatePem = encryptPrivateKeyToPem(pair.getPrivate(), passphrase);

        return new KeyRecord(
                alias.trim(),
                "RSA",
                keySize,
                fingerprint,
                publicPem,
                encryptedPrivatePem,
                Instant.now()
        );
    }

    /**
     * Computes colon-separated uppercase SHA-256 fingerprint of an X.509 encoded public key.
     */
    public String computeFingerprint(PublicKey publicKey) throws GeneralSecurityException {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(publicKey.getEncoded());
        StringBuilder sb = new StringBuilder(digest.length * 3);
        for (int i = 0; i < digest.length; i++) {
            if (i > 0) {
                sb.append(':');
            }
            sb.append(String.format("%02X", digest[i]));
        }
        return sb.toString();
    }

    public String encodePublicKeyPem(PublicKey publicKey) {
        return toPem(PUB_HEADER, PUB_FOOTER, publicKey.getEncoded());
    }

    public PublicKey decodePublicKeyPem(String pem) throws GeneralSecurityException {
        byte[] der = parsePem(pem, PUB_HEADER, PUB_FOOTER);
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
    }

    public String encryptPrivateKeyToPem(PrivateKey privateKey, char[] passphrase)
            throws GeneralSecurityException {
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        secureRandom.nextBytes(salt);
        secureRandom.nextBytes(iv);

        SecretKey aesKey = deriveAesKey(passphrase, salt);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] ciphertext = cipher.doFinal(privateKey.getEncoded());

        ByteBuffer buffer = ByteBuffer.allocate(SALT_BYTES + IV_BYTES + ciphertext.length);
        buffer.put(salt);
        buffer.put(iv);
        buffer.put(ciphertext);

        return toPem(ENC_PRIV_HEADER, ENC_PRIV_FOOTER, buffer.array());
    }

    public PrivateKey decryptPrivateKeyFromPem(String pem, char[] passphrase)
            throws GeneralSecurityException {
        if (pem.contains(PRIV_HEADER)) {
            byte[] der = parsePem(pem, PRIV_HEADER, PRIV_FOOTER);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        }
        if (passphrase == null || passphrase.length == 0) {
            throw new IllegalArgumentException("Passphrase is required to unlock this private key.");
        }
        byte[] payload = parsePem(pem, ENC_PRIV_HEADER, ENC_PRIV_FOOTER);
        if (payload.length <= SALT_BYTES + IV_BYTES) {
            throw new GeneralSecurityException("Malformed encrypted private key payload.");
        }
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        buffer.get(salt);
        buffer.get(iv);
        byte[] ciphertext = new byte[buffer.remaining()];
        buffer.get(ciphertext);

        SecretKey aesKey = deriveAesKey(passphrase, salt);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] pkcs8 = cipher.doFinal(ciphertext);

        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
    }

    /**
     * Imports a public key PEM file into a {@link KeyRecord} (verification-only key).
     */
    public KeyRecord importPublicKeyPem(String alias, String publicPem) throws GeneralSecurityException {
        PublicKey publicKey = decodePublicKeyPem(publicPem);
        int keySize = (publicKey instanceof RSAKey rsa) ? rsa.getModulus().bitLength() : 2048;
        String fingerprint = computeFingerprint(publicKey);
        return new KeyRecord(
                alias.trim(),
                "RSA",
                keySize,
                fingerprint,
                encodePublicKeyPem(publicKey),
                null,
                Instant.now()
        );
    }

    /**
     * Imports an encrypted SignIt private key PEM (or unencrypted PKCS#8 PEM) together with
     * its matching public key PEM into a {@link KeyRecord}.
     */
    public KeyRecord importKeyPairPem(String alias, String publicPem, String privatePem, char[] passphrase)
            throws GeneralSecurityException {
        PublicKey publicKey = decodePublicKeyPem(publicPem);
        PrivateKey privateKey = decryptPrivateKeyFromPem(privatePem, passphrase);

        int keySize = (publicKey instanceof RSAKey rsa) ? rsa.getModulus().bitLength() : 2048;
        String fingerprint = computeFingerprint(publicKey);
        String normalizedEncrypted = encryptPrivateKeyToPem(privateKey, passphrase);

        return new KeyRecord(
                alias.trim(),
                "RSA",
                keySize,
                fingerprint,
                encodePublicKeyPem(publicKey),
                normalizedEncrypted,
                Instant.now()
        );
    }

    private SecretKey deriveAesKey(char[] passphrase, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, 256);
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] keyBytes = factory.generateSecret(spec).getEncoded();
        return new SecretKeySpec(keyBytes, "AES");
    }

    private String toPem(String header, String footer, byte[] der) {
        String encoded = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(der);
        return header + "\n" + encoded + "\n" + footer + "\n";
    }

    private byte[] parsePem(String pem, String header, String footer) throws GeneralSecurityException {
        if (pem == null || !pem.contains(header) || !pem.contains(footer)) {
            throw new GeneralSecurityException("Invalid PEM format: missing " + header);
        }
        String body = pem
                .replace(header, "")
                .replace(footer, "")
                .replaceAll("\\s+", "");
        return Base64.getDecoder().decode(body);
    }
}
