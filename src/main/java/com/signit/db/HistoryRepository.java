package com.signit.db;

import com.signit.model.HistoryRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;

/**
 * SQLite repository for {@link HistoryRecord} audit entries and dashboard statistics.
 */
public class HistoryRepository extends BaseRepository<HistoryRecord, Long> {

    public HistoryRepository(DatabaseManager dbManager) {
        super(dbManager);
    }

    @Override
    protected String getTableName() {
        return "history";
    }

    @Override
    protected HistoryRecord mapRow(ResultSet rs) throws SQLException {
        HistoryRecord record = new HistoryRecord();
        record.setId(rs.getLong("id"));
        record.setDocumentName(rs.getString("document_name"));
        record.setDocumentPath(rs.getString("document_path"));
        record.setDocumentSize(rs.getLong("document_size"));
        record.setDocumentHash(rs.getString("document_hash"));
        record.setOperationType(HistoryRecord.OperationType.valueOf(rs.getString("operation_type")));
        record.setStatus(HistoryRecord.Status.valueOf(rs.getString("status")));
        record.setKeyFingerprint(rs.getString("key_fingerprint"));
        record.setDetails(rs.getString("details"));
        record.setCreatedAt(Instant.parse(rs.getString("created_at")));
        return record;
    }

    @Override
    public HistoryRecord save(HistoryRecord entity) throws SQLException {
        String sql = """
                INSERT INTO history (document_name, document_path, document_size, document_hash,
                                     operation_type, status, key_fingerprint, details, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, entity.getDocumentName());
            ps.setString(2, entity.getDocumentPath());
            ps.setLong(3, entity.getDocumentSize());
            ps.setString(4, entity.getDocumentHash());
            ps.setString(5, entity.getOperationType().name());
            ps.setString(6, entity.getStatus().name());
            ps.setString(7, entity.getKeyFingerprint());
            ps.setString(8, entity.getDetails());
            ps.setString(9, entity.getCreatedAt().toString());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    entity.setId(keys.getLong(1));
                }
            }
        }
        return entity;
    }

    public List<HistoryRecord> findRecent(int limit) throws SQLException {
        return queryList("SELECT * FROM history ORDER BY id DESC LIMIT ?", limit);
    }

    public long countSignedDocuments() throws SQLException {
        return queryCount("SELECT COUNT(*) FROM history WHERE operation_type = 'SIGN' AND status = 'SUCCESS'");
    }

    public long countVerifiedDocuments() throws SQLException {
        return queryCount("SELECT COUNT(*) FROM history WHERE operation_type = 'VERIFY' AND status = 'VALID'");
    }

    public long countFailedVerifications() throws SQLException {
        return queryCount("SELECT COUNT(*) FROM history WHERE operation_type = 'VERIFY' AND status IN ('INVALID', 'FAILED')");
    }
}
