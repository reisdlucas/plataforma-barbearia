package br.com.plataformabarbearias.autenticacao.repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class MfaRepository {

    private final JdbcTemplate jdbcTemplate;

    public MfaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean possuiMfaAtivo(UUID userId) {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM mfa_methods WHERE user_id = ? AND enabled_at IS NOT NULL
                """, Integer.class, userId);
        return quantidade != null && quantidade > 0;
    }

    public List<String> metodosAtivos(UUID userId) {
        return jdbcTemplate.queryForList("""
                SELECT method_type FROM mfa_methods
                 WHERE user_id = ? AND enabled_at IS NOT NULL ORDER BY method_type
                """, String.class, userId);
    }

    public void criarDesafio(UUID userId, String token) {
        jdbcTemplate.update("""
                INSERT INTO mfa_login_challenges (id, user_id, challenge_sha256, expires_at)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP + INTERVAL '5 minutes')
                """, UUID.randomUUID(), userId, hash(token));
    }

    public Optional<DesafioMfa> buscarDesafio(String token) {
        List<DesafioMfa> desafios = jdbcTemplate.query("""
                SELECT id, user_id, expires_at, failed_attempts
                  FROM mfa_login_challenges
                 WHERE challenge_sha256 = ? AND consumed_at IS NULL
                   AND expires_at > CURRENT_TIMESTAMP AND failed_attempts < 3
                """, (rs, rowNum) -> new DesafioMfa(rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class), rs.getTimestamp("expires_at").toInstant(),
                rs.getInt("failed_attempts")), hash(token));
        return desafios.stream().findFirst();
    }

    public void falhaDesafio(UUID challengeId) {
        jdbcTemplate.update("""
                UPDATE mfa_login_challenges
                   SET failed_attempts = LEAST(failed_attempts + 1, 3),
                       consumed_at = CASE WHEN failed_attempts + 1 >= 3 THEN CURRENT_TIMESTAMP ELSE consumed_at END
                 WHERE id = ? AND consumed_at IS NULL
                """, challengeId);
    }

    public boolean consumirDesafio(UUID challengeId) {
        return jdbcTemplate.update("""
                UPDATE mfa_login_challenges SET consumed_at = CURRENT_TIMESTAMP
                 WHERE id = ? AND consumed_at IS NULL AND expires_at > CURRENT_TIMESTAMP AND failed_attempts < 3
                """, challengeId) == 1;
    }

    public void salvarTotpPendente(UUID userId, byte[] secretCifrado) {
        jdbcTemplate.update("""
                INSERT INTO mfa_methods (id, user_id, method_type, secret_ciphertext)
                VALUES (?, ?, 'TOTP', ?)
                ON CONFLICT (user_id, method_type) DO UPDATE
                    SET secret_ciphertext = EXCLUDED.secret_ciphertext,
                        enabled_at = NULL, created_at = CURRENT_TIMESTAMP
                """, UUID.randomUUID(), userId, secretCifrado);
    }

    public Optional<byte[]> buscarTotpCifrado(UUID userId) {
        List<byte[]> segredos = jdbcTemplate.query("""
                SELECT secret_ciphertext FROM mfa_methods
                 WHERE user_id = ? AND method_type = 'TOTP'
                """, (rs, rowNum) -> rs.getBytes("secret_ciphertext"), userId);
        return segredos.stream().findFirst();
    }

    public boolean totpAtivo(UUID userId) {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM mfa_methods
                 WHERE user_id = ? AND method_type = 'TOTP' AND enabled_at IS NOT NULL
                """, Integer.class, userId);
        return quantidade != null && quantidade == 1;
    }

    public boolean emailMfaAtivo(UUID userId) {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM mfa_methods
                 WHERE user_id = ? AND method_type = 'EMAIL' AND enabled_at IS NOT NULL
                """, Integer.class, userId);
        return quantidade != null && quantidade == 1;
    }

    public void salvarEmailMfaPendente(UUID userId, String email) {
        jdbcTemplate.update("""
                INSERT INTO mfa_methods (id, user_id, method_type, destination_normalized)
                VALUES (?, ?, 'EMAIL', ?)
                ON CONFLICT (user_id, method_type) DO UPDATE
                    SET destination_normalized = EXCLUDED.destination_normalized,
                        enabled_at = NULL, created_at = CURRENT_TIMESTAMP
                """, UUID.randomUUID(), userId, email);
    }

    public void ativarEmailMfa(UUID userId) {
        jdbcTemplate.update("""
                UPDATE mfa_methods SET enabled_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND method_type = 'EMAIL' AND enabled_at IS NULL
                """, userId);
    }

    public void criarCodigoEmail(UUID userId, String email, String finalidade, byte[] hmac, int validadeMinutos) {
        jdbcTemplate.update("""
                UPDATE contact_verification_challenges SET consumed_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND contact_type = 'EMAIL' AND purpose = ? AND consumed_at IS NULL
                """, userId, finalidade);
        jdbcTemplate.update("""
                INSERT INTO contact_verification_challenges
                    (id, user_id, contact_type, destination_normalized, purpose, code_hmac, expires_at)
                VALUES (?, ?, 'EMAIL', ?, ?, ?, CURRENT_TIMESTAMP + make_interval(mins => ?))
                """, UUID.randomUUID(), userId, email, finalidade, hmac, validadeMinutos);
    }

    public boolean consumirCodigoEmail(UUID userId, String email, String finalidade, byte[] hmac) {
        return jdbcTemplate.update("""
                UPDATE contact_verification_challenges SET consumed_at = CURRENT_TIMESTAMP
                 WHERE id = (
                     SELECT id FROM contact_verification_challenges
                      WHERE user_id = ? AND contact_type = 'EMAIL' AND destination_normalized = ?
                        AND purpose = ? AND consumed_at IS NULL AND expires_at > CURRENT_TIMESTAMP
                        AND failed_attempts < 3
                      ORDER BY created_at DESC LIMIT 1
                 ) AND code_hmac = ?
                """, userId, email, finalidade, hmac) == 1;
    }

    public void falharCodigoEmail(UUID userId, String finalidade) {
        jdbcTemplate.update("""
                UPDATE contact_verification_challenges
                   SET failed_attempts = LEAST(failed_attempts + 1, 3),
                       consumed_at = CASE WHEN failed_attempts + 1 >= 3 THEN CURRENT_TIMESTAMP ELSE consumed_at END
                 WHERE id = (
                     SELECT id FROM contact_verification_challenges
                      WHERE user_id = ? AND contact_type = 'EMAIL' AND purpose = ?
                        AND consumed_at IS NULL AND expires_at > CURRENT_TIMESTAMP AND failed_attempts < 3
                      ORDER BY created_at DESC LIMIT 1
                 )
                """, userId, finalidade);
    }

    public void ativarTotp(UUID userId) {
        jdbcTemplate.update("""
                UPDATE mfa_methods SET enabled_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND method_type = 'TOTP' AND enabled_at IS NULL
                """, userId);
    }

    public UUID substituirCodigosRecuperacao(UUID userId, List<String> hashes) {
        jdbcTemplate.update("""
                UPDATE recovery_codes SET revoked_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND revoked_at IS NULL AND used_at IS NULL
                """, userId);
        UUID generationId = UUID.randomUUID();
        for (String codeHash : hashes) {
            jdbcTemplate.update("""
                    INSERT INTO recovery_codes (id, user_id, generation_id, code_sha256)
                    VALUES (?, ?, ?, ?)
                    """, UUID.randomUUID(), userId, generationId, codeHash);
        }
        return generationId;
    }

    public boolean consumirCodigoRecuperacao(UUID userId, String codeHash) {
        return jdbcTemplate.update("""
                UPDATE recovery_codes SET used_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND code_sha256 = ? AND used_at IS NULL AND revoked_at IS NULL
                """, userId, codeHash) == 1;
    }

    private String hash(String value) {
        try {
            byte[] result = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(result);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível", exception);
        }
    }

    public record DesafioMfa(UUID id, UUID userId, Instant expiraEm, int tentativasFalhas) {
    }
}
