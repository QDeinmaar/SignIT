package com.signit.model;

import java.time.Instant;

/**
 * Represents a signing or verification operation logged in SQLite history.
 */
public class HistoryRecord {
    public enum OperationType {
        SIGN,
        VERIFY
    }

    public enum Status {
        SUCCESS,
        VALID,
        INVALID,
        FAILED
    }

    private long id;
    private String documentName;
    private String documentPath;
    private long documentSize;
    private String documentHash;
    private OperationType operationType;
    private Status status;
    private String keyFingerprint;
    private String details;
    private Instant createdAt;

    public HistoryRecord() {
    }

    public HistoryRecord(String documentName, String documentPath, long documentSize, String documentHash,
                         OperationType operationType, Status status, String keyFingerprint,
                         String details, Instant createdAt) {
        this.documentName = documentName;
        this.documentPath = documentPath;
        this.documentSize = documentSize;
        this.documentHash = documentHash;
        this.operationType = operationType;
        this.status = status;
        this.keyFingerprint = keyFingerprint;
        this.details = details;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getDocumentName() {
        return documentName;
    }

    public void setDocumentName(String documentName) {
        this.documentName = documentName;
    }

    public String getDocumentPath() {
        return documentPath;
    }

    public void setDocumentPath(String documentPath) {
        this.documentPath = documentPath;
    }

    public long getDocumentSize() {
        return documentSize;
    }

    public void setDocumentSize(long documentSize) {
        this.documentSize = documentSize;
    }

    public String getDocumentHash() {
        return documentHash;
    }

    public void setDocumentHash(String documentHash) {
        this.documentHash = documentHash;
    }

    public OperationType getOperationType() {
        return operationType;
    }

    public void setOperationType(OperationType operationType) {
        this.operationType = operationType;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public String getKeyFingerprint() {
        return keyFingerprint;
    }

    public void setKeyFingerprint(String keyFingerprint) {
        this.keyFingerprint = keyFingerprint;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
