# SignIt — Secure Digital Document Signing & Verification

SignIt is a JavaFX desktop application for cryptographic document signing and verification using **RSASSA-PSS (SHA-256)**, an embedded **SQLite** audit ledger, and a **multithreaded batch processing** engine.

## Features

1. **Dashboard** — Total signed documents, total verified documents, failed verification attempts, recent activity feed, and quick navigation actions.
2. **Sign Document** — Drag-and-drop or browse upload, document metadata & live SHA-256 digest inspection, private key selection with passphrase unlocking, signing progress indicator, and `.signit` package export.
3. **Verify Document** — Import `.signit` packages, inspect manifest metadata, auto-match or import public keys, verify SHA-256 integrity + RSA-PSS signature, and export verification reports.
4. **Key Management** — Generate 2048/3072/4096-bit RSA key pairs, inspect SHA-256 public key fingerprints, export public keys (`.pem`), export AES-256-GCM + PBKDF2 encrypted private keys, and import existing PEM keys.
5. **History** — Searchable, filterable SQLite audit trail of all signing and verification operations.
6. **Batch Processing** — Concurrent multithreaded signing or verification across multiple documents with per-item progress bars and summary results.

## Architecture & OOP Design

- **Abstraction & Polymorphism**:
  - `CryptoAlgorithm` / `AbstractCryptoSigner` -> `RsaPssSha256Signer`
  - `AbstractDocumentTask` -> `SignDocumentTask`, `VerifyDocumentTask`
  - `BaseRepository<T, ID>` -> `KeyRepository`, `HistoryRepository`
  - `AbstractScreenController` -> all 6 JavaFX screen controllers
- **Persistence**: Embedded SQLite database at `~/.signit/signit.db`.
- **Concurrency**: Bounded `ExecutorService` thread pool in `BatchProcessingService`.

## Running & Testing

```bash
# Run unit & integration tests
./mvnw test

# Launch the JavaFX desktop application
./mvnw javafx:run
```
