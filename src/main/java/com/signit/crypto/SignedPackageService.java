package com.signit.crypto;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.signit.model.KeyRecord;
import com.signit.model.SignedPackageManifest;
import com.signit.model.VerificationResult;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.time.Instant;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Creates and verifies self-contained .signit ZIP packages containing:
 * - manifest.json
 * - signature.sig
 * - document/&lt;original-filename&gt;
 */
public class SignedPackageService {

    private static final String ENTRY_MANIFEST = "manifest.json";
    private static final String ENTRY_SIGNATURE = "signature.sig";
    private static final String ENTRY_DOC_PREFIX = "document/";

    private final AbstractCryptoSigner signer;
    private final KeyManagerService keyManager;
    private final Gson gson;

    public SignedPackageService(AbstractCryptoSigner signer, KeyManagerService keyManager) {
        this.signer = Objects.requireNonNull(signer);
        this.keyManager = Objects.requireNonNull(keyManager);
        this.gson = new GsonBuilder().setPrettyPrinting().create();
    }

    /**
     * Signs {@code documentPath} with {@code privateKey} and writes a .signit package to {@code outputPackagePath}.
     */
    public SignedPackageManifest createSignedPackage(Path documentPath, Path outputPackagePath,
                                                     KeyRecord keyRecord, PrivateKey privateKey)
            throws IOException, GeneralSecurityException {
        Objects.requireNonNull(documentPath, "documentPath must not be null");
        Objects.requireNonNull(outputPackagePath, "outputPackagePath must not be null");
        Objects.requireNonNull(keyRecord, "keyRecord must not be null");
        Objects.requireNonNull(privateKey, "privateKey must not be null");

        String docName = documentPath.getFileName().toString();
        long docSize = Files.size(documentPath);
        String sha256 = signer.hashFile(documentPath);
        byte[] signatureBytes = signer.signFile(documentPath, privateKey);

        SignedPackageManifest manifest = new SignedPackageManifest();
        manifest.setDocumentName(docName);
        manifest.setDocumentSize(docSize);
        manifest.setDocumentFormat(extractFormat(docName));
        manifest.setSha256Hash(sha256);
        manifest.setAlgorithm(signer.getAlgorithmName());
        manifest.setSignerAlias(keyRecord.getAlias());
        manifest.setSignerFingerprint(keyRecord.getFingerprint());
        manifest.setSignedAt(Instant.now().toString());

        if (outputPackagePath.getParent() != null) {
            Files.createDirectories(outputPackagePath.getParent());
        }

        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(outputPackagePath))) {
            zos.putNextEntry(new ZipEntry(ENTRY_MANIFEST));
            zos.write(gson.toJson(manifest).getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry(ENTRY_SIGNATURE));
            zos.write(signatureBytes);
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry(ENTRY_DOC_PREFIX + docName));
            Files.copy(documentPath, zos);
            zos.closeEntry();
        }

        return manifest;
    }

    /**
     * Reads only the manifest from a .signit package without verifying the signature yet.
     */
    public SignedPackageManifest inspectPackage(Path packagePath) throws IOException {
        ParsedPackage parsed = readPackage(packagePath);
        return parsed.manifest;
    }

    /**
     * Verifies a .signit package's document hash and RSA-PSS SHA-256 signature against {@code publicKey}.
     */
    public VerificationResult verifyPackage(Path packagePath, KeyRecord keyRecord)
            throws IOException, GeneralSecurityException {
        Objects.requireNonNull(packagePath, "packagePath must not be null");
        Objects.requireNonNull(keyRecord, "keyRecord must not be null");

        ParsedPackage parsed = readPackage(packagePath);
        PublicKey publicKey = keyManager.decodePublicKeyPem(keyRecord.getPublicKeyPem());

        String computedHash = signer.hashBytes(parsed.documentBytes);
        String expectedHash = parsed.manifest.getSha256Hash();
        boolean hashMatches = computedHash.equalsIgnoreCase(expectedHash);

        boolean signatureValid = false;
        try {
            signatureValid = signer.verifyBytes(parsed.documentBytes, parsed.signatureBytes, publicKey);
        } catch (GeneralSecurityException ex) {
            signatureValid = false;
        }

        boolean valid = hashMatches && signatureValid;
        String message;
        if (valid) {
            message = "Cryptographic signature and SHA-256 document integrity verified.";
        } else if (!hashMatches && !signatureValid) {
            message = "INTEGRITY BREACH: Document hash mismatch and RSA-PSS signature verification failed.";
        } else if (!hashMatches) {
            message = "INTEGRITY BREACH: Document SHA-256 hash does not match manifest.";
        } else {
            message = "SIGNATURE INVALID: RSA-PSS signature does not match the selected public key.";
        }

        return new VerificationResult(
                valid,
                hashMatches,
                signatureValid,
                computedHash,
                expectedHash,
                parsed.manifest,
                keyRecord.getFingerprint(),
                message,
                Instant.now()
        );
    }

    private ParsedPackage readPackage(Path packagePath) throws IOException {
        SignedPackageManifest manifest = null;
        byte[] signatureBytes = null;
        byte[] documentBytes = null;

        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(packagePath))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (ENTRY_MANIFEST.equals(name)) {
                    String json = new String(readAllBytes(zis), StandardCharsets.UTF_8);
                    manifest = gson.fromJson(json, SignedPackageManifest.class);
                } else if (ENTRY_SIGNATURE.equals(name)) {
                    signatureBytes = readAllBytes(zis);
                } else if (name.startsWith(ENTRY_DOC_PREFIX) && !entry.isDirectory()) {
                    documentBytes = readAllBytes(zis);
                }
                zis.closeEntry();
            }
        }

        if (manifest == null || signatureBytes == null || documentBytes == null) {
            throw new IOException("Invalid .signit package: missing manifest, signature, or document entry.");
        }
        return new ParsedPackage(manifest, signatureBytes, documentBytes);
    }

    private static byte[] readAllBytes(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            baos.write(buffer, 0, read);
        }
        return baos.toByteArray();
    }

    public static String extractFormat(String fileName) {
        int idx = fileName.lastIndexOf('.');
        if (idx > 0 && idx < fileName.length() - 1) {
            return fileName.substring(idx + 1).toUpperCase();
        }
        return "FILE";
    }

    private record ParsedPackage(
            SignedPackageManifest manifest,
            byte[] signatureBytes,
            byte[] documentBytes
    ) {
    }
}
