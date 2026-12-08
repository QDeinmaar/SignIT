package com.signit.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Manages the embedded SQLite database connection and schema lifecycle.
 */
public class DatabaseManager {

    private final String jdbcUrl;

    public DatabaseManager() {
        Path appDir = Paths.get(System.getProperty("user.home"), ".signit");
        try {
            Files.createDirectories(appDir);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create SignIt data directory: " + appDir, e);
        }
        this.jdbcUrl = "jdbc:sqlite:" + appDir.resolve("signit.db");
        initializeSchema();
    }

    public DatabaseManager(Path dbPath) {
        if (dbPath.getParent() != null) {
            try {
                Files.createDirectories(dbPath.getParent());
            } catch (IOException e) {
                throw new IllegalStateException("Failed to create database directory", e);
            }
        }
        this.jdbcUrl = "jdbc:sqlite:" + dbPath;
        initializeSchema();
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    private void initializeSchema() {
        String createKeysTable = """
                CREATE TABLE IF NOT EXISTS keys (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    alias TEXT NOT NULL,
                    algorithm TEXT NOT NULL,
                    key_size INTEGER NOT NULL,
                    fingerprint TEXT NOT NULL UNIQUE,
                    public_key_pem TEXT NOT NULL,
                    encrypted_private_key_pem TEXT,
                    created_at TEXT NOT NULL
                );
                """;

        String createHistoryTable = """
                CREATE TABLE IF NOT EXISTS history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    document_name TEXT NOT NULL,
                    document_path TEXT NOT NULL,
                    document_size INTEGER NOT NULL,
                    document_hash TEXT NOT NULL,
                    operation_type TEXT NOT NULL,
                    status TEXT NOT NULL,
                    key_fingerprint TEXT,
                    details TEXT,
                    created_at TEXT NOT NULL
                );
                """;

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(createKeysTable);
            stmt.execute(createHistoryTable);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize SQLite schema", e);
        }
    }
}
