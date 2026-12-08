package com.signit.model;

/**
 * Metadata manifest embedded inside a .signit signed document package.
 */
public class SignedPackageManifest {
    private String version = "1.0";
    private String documentName;
    private long documentSize;
    private String documentFormat;
    private String sha256Hash;
    private String algorithm;
    private String signerAlias;
    private String signerFingerprint;
    private String signedAt;

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getDocumentName() {
        return documentName;
    }

    public void setDocumentName(String documentName) {
        this.documentName = documentName;
    }

    public long getDocumentSize() {
        return documentSize;
    }

    public void setDocumentSize(long documentSize) {
        this.documentSize = documentSize;
    }

    public String getDocumentFormat() {
        return documentFormat;
    }

    public void setDocumentFormat(String documentFormat) {
        this.documentFormat = documentFormat;
    }

    public String getSha256Hash() {
        return sha256Hash;
    }

    public void setSha256Hash(String sha256Hash) {
        this.sha256Hash = sha256Hash;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(String algorithm) {
        this.algorithm = algorithm;
    }

    public String getSignerAlias() {
        return signerAlias;
    }

    public void setSignerAlias(String signerAlias) {
        this.signerAlias = signerAlias;
    }

    public String getSignerFingerprint() {
        return signerFingerprint;
    }

    public void setSignerFingerprint(String signerFingerprint) {
        this.signerFingerprint = signerFingerprint;
    }

    public String getSignedAt() {
        return signedAt;
    }

    public void setSignedAt(String signedAt) {
        this.signedAt = signedAt;
    }
}
