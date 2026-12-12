package br.com.plataformabarbearias.autenticacao.repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SessaoRepository {

    private final JdbcTemplate jdbcTemplate;

    public SessaoRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public static String hashIdSessao(String sessionId) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(sessionId.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível", exception);
        }
    }

    public void registrar(UUID userId, String sessionId, String device, String userAgent, String ipAddress) {
        jdbcTemplate.update("""
                INSERT INTO user_sessions (id, user_id, session_id_sha256, device_label, user_agent, ip_address)
                VALUES (?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), userId, hashIdSessao(sessionId), limitar(device, 160),
                limitar(userAgent, 512), limitar(ipAddress, 45));
    }

    public boolean validarEAtualizar(UUID userId, String sessionId) {
        int atualizadas = jdbcTemplate.update("""
                UPDATE user_sessions
                   SET last_activity_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND session_id_sha256 = ? AND revoked_at IS NULL
                """, userId, hashIdSessao(sessionId));
        return atualizadas == 1;
    }

    public boolean dispositivoConhecido(UUID userId, String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return false;
        }
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM user_sessions WHERE user_id = ? AND user_agent = ?
                """, Integer.class, userId, limitar(userAgent, 512));
        return quantidade != null && quantidade > 0;
    }

    public List<SessaoResumo> listar(UUID userId) {
        return jdbcTemplate.query("""
                SELECT id, device_label, user_agent, ip_address, created_at, last_activity_at
                  FROM user_sessions
                 WHERE user_id = ? AND revoked_at IS NULL
                 ORDER BY last_activity_at DESC
                """, (rs, rowNum) -> new SessaoResumo(rs.getObject("id", UUID.class),
                rs.getString("device_label"), rs.getString("user_agent"), rs.getString("ip_address"),
                rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("last_activity_at").toInstant()), userId);
    }

    public boolean revogar(UUID userId, UUID sessionRecordId) {
        return jdbcTemplate.update("""
                UPDATE user_sessions SET revoked_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND id = ? AND revoked_at IS NULL
                """, userId, sessionRecordId) == 1;
    }

    public boolean revogarAtual(UUID userId, String sessionId) {
        return jdbcTemplate.update("""
                UPDATE user_sessions SET revoked_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND session_id_sha256 = ? AND revoked_at IS NULL
                """, userId, hashIdSessao(sessionId)) == 1;
    }

    public boolean ehSessaoAtual(UUID userId, UUID sessionRecordId, String sessionIdAtual) {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM user_sessions
                 WHERE user_id = ? AND id = ? AND session_id_sha256 = ? AND revoked_at IS NULL
                """, Integer.class, userId, sessionRecordId, hashIdSessao(sessionIdAtual));
        return quantidade != null && quantidade == 1;
    }

    public int revogarOutras(UUID userId, String sessionIdAtual) {
        return jdbcTemplate.update("""
                UPDATE user_sessions SET revoked_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND session_id_sha256 <> ? AND revoked_at IS NULL
                """, userId, hashIdSessao(sessionIdAtual));
    }

    public void revogarTodas(UUID userId) {
        jdbcTemplate.update("""
                UPDATE user_sessions SET revoked_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND revoked_at IS NULL
                """, userId);
    }

    private String limitar(String valor, int limite) {
        if (valor == null) {
            return null;
        }
        return valor.length() <= limite ? valor : valor.substring(0, limite);
    }

    public record SessaoResumo(UUID id, String dispositivo, String agenteUsuario, String ip,
            java.time.Instant criadaEm, java.time.Instant ultimaAtividade) {
    }
}
