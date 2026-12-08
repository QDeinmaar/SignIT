package com.signit;

import com.signit.crypto.KeyManagerService;
import com.signit.crypto.RsaPssSha256Signer;
import com.signit.crypto.SignedPackageService;
import com.signit.model.KeyRecord;
import com.signit.model.VerificationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class CryptoAndPackageTest {

    @TempDir
    Path tempDir;

    @Test
    void signAndVerifyPackageSucceedsAndDetectsTampering() throws Exception {
        KeyManagerService keyManager = new KeyManagerService();
        RsaPssSha256Signer signer = new RsaPssSha256Signer();
        SignedPackageService packageService = new SignedPackageService(signer, keyManager);

        char[] passphrase = "StrongPassword!2026".toCharArray();
        KeyRecord keyRecord = keyManager.generateRsaKeyPair("TestKey", 2048, passphrase);
        assertNotNull(keyRecord.getFingerprint());
        assertTrue(keyRecord.getFingerprint().contains(":"));
        assertTrue(keyRecord.hasPrivateKey());

        // Wrong passphrase must fail
        assertThrows(GeneralSecurityException.class, () ->
                keyManager.decryptPrivateKeyFromPem(keyRecord.getEncryptedPrivateKeyPem(), "wrong".toCharArray()));

        PrivateKey privateKey = keyManager.decryptPrivateKeyFromPem(keyRecord.getEncryptedPrivateKeyPem(), passphrase);

        Path docPath = tempDir.resolve("contract.txt");
        Files.writeString(docPath, "Confidential Agreement v1.0", StandardCharsets.UTF_8);

        Path pkgPath = tempDir.resolve("contract.txt.signit");
        packageService.createSignedPackage(docPath, pkgPath, keyRecord, privateKey);

        // Valid verification
        VerificationResult validResult = packageService.verifyPackage(pkgPath, keyRecord);
        assertTrue(validResult.isValid());
        assertTrue(validResult.isHashMatches());
        assertTrue(validResult.isSignatureValid());

        // Wrong public key must fail signature check
        KeyRecord otherKey = keyManager.generateRsaKeyPair("OtherKey", 2048, passphrase);
        VerificationResult wrongKeyResult = packageService.verifyPackage(pkgPath, otherKey);
        assertFalse(wrongKeyResult.isValid());
        assertTrue(wrongKeyResult.isHashMatches());
        assertFalse(wrongKeyResult.isSignatureValid());

        // Tamper document inside .signit ZIP
        Path tamperedPkg = tempDir.resolve("tampered.signit");
        tamperDocumentInZip(pkgPath, tamperedPkg, "TAMPERED CONTENT".getBytes(StandardCharsets.UTF_8));

        VerificationResult tamperedResult = packageService.verifyPackage(tamperedPkg, keyRecord);
        assertFalse(tamperedResult.isValid());
        assertFalse(tamperedResult.isHashMatches());
        assertFalse(tamperedResult.isSignatureValid());
    }

    private void tamperDocumentInZip(Path srcZip, Path dstZip, byte[] newContent) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(srcZip));
             ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(dstZip))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                zos.putNextEntry(new ZipEntry(entry.getName()));
                if (entry.getName().startsWith("document/")) {
                    zos.write(newContent);
                } else {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    zis.transferTo(baos);
                    zos.write(baos.toByteArray());
                }
                zos.closeEntry();
                zis.closeEntry();
            }
        }
    }
}
