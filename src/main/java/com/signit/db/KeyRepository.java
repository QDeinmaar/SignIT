package com.signit.db;

import com.signit.model.KeyRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * SQLite repository for {@link KeyRecord} entities.
 */
public class KeyRepository extends BaseRepository<KeyRecord, Long> {

    public KeyRepository(DatabaseManager dbManager) {
        super(dbManager);
    }

    @Override
    protected String getTableName() {
        return "keys";
    }

    @Override
    protected KeyRecord mapRow(ResultSet rs) throws SQLException {
        KeyRecord record = new KeyRecord();
        record.setId(rs.getLong("id"));
        record.setAlias(rs.getString("alias"));
        record.setAlgorithm(rs.getString("algorithm"));
        record.setKeySize(rs.getInt("key_size"));
        record.setFingerprint(rs.getString("fingerprint"));
        record.setPublicKeyPem(rs.getString("public_key_pem"));
        record.setEncryptedPrivateKeyPem(rs.getString("encrypted_private_key_pem"));
        record.setCreatedAt(Instant.parse(rs.getString("created_at")));
        return record;
    }

    @Override
    public KeyRecord save(KeyRecord entity) throws SQLException {
        String sql = """
                INSERT INTO keys (alias, algorithm, key_size, fingerprint, public_key_pem, encrypted_private_key_pem, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(fingerprint) DO UPDATE SET
                    alias = excluded.alias,
                    encrypted_private_key_pem = COALESCE(excluded.encrypted_private_key_pem, keys.encrypted_private_key_pem)
                """;
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, entity.getAlias());
            ps.setString(2, entity.getAlgorithm());
            ps.setInt(3, entity.getKeySize());
            ps.setString(4, entity.getFingerprint());
            ps.setString(5, entity.getPublicKeyPem());
            ps.setString(6, entity.getEncryptedPrivateKeyPem());
            ps.setString(7, entity.getCreatedAt().toString());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    entity.setId(keys.getLong(1));
                }
            }
        }
        return entity;
    }

    public Optional<KeyRecord> findByFingerprint(String fingerprint) throws SQLException {
        List<KeyRecord> list = queryList("SELECT * FROM keys WHERE fingerprint = ?", fingerprint);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public List<KeyRecord> findSigningKeys() throws SQLException {
        return queryList("SELECT * FROM keys WHERE encrypted_private_key_pem IS NOT NULL ORDER BY id DESC");
    }
}
