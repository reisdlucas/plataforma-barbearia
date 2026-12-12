package br.com.plataformabarbearias.autenticacao.repository;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Repository;

@Repository
public class UsuarioAutenticacaoRepository {

    private final JdbcTemplate jdbcTemplate;

    public UsuarioAutenticacaoRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<ContaAutenticada> buscarPorEmail(String email) {
        List<ContaAutenticada> contas = jdbcTemplate.query("""
                SELECT u.id, u.full_name, u.email_normalized, u.status,
                       c.password_hash, c.locked_until,
                       c.password_changed_at + make_interval(days => s.password_expiration_days)
                           <= CURRENT_TIMESTAMP AS senha_expirada
                  FROM users u
                  JOIN user_credentials c ON c.user_id = u.id
                  CROSS JOIN global_auth_settings s
                 WHERE u.email_normalized = ?
                """, (rs, rowNum) -> {
            UUID id = rs.getObject("id", UUID.class);
            Timestamp bloqueio = rs.getTimestamp("locked_until");
            return new ContaAutenticada(id, rs.getString("full_name"),
                    rs.getString("email_normalized"), rs.getString("password_hash"),
                    rs.getString("status"), bloqueio == null ? null : bloqueio.toInstant(),
                    buscarPapeis(id), rs.getBoolean("senha_expirada"));
        }, email);
        return contas.stream().findFirst();
    }

    public ContaAutenticada exigirPorEmail(String email) {
        return buscarPorEmail(email).orElseThrow(() -> new UsernameNotFoundException("Conta não encontrada"));
    }

    public ContaAutenticada exigirPorId(UUID userId) {
        List<ContaAutenticada> contas = jdbcTemplate.query("""
                SELECT u.id, u.full_name, u.email_normalized, u.status,
                       c.password_hash, c.locked_until,
                       c.password_changed_at + make_interval(days => s.password_expiration_days)
                           <= CURRENT_TIMESTAMP AS senha_expirada
                  FROM users u
                  JOIN user_credentials c ON c.user_id = u.id
                  CROSS JOIN global_auth_settings s
                 WHERE u.id = ?
                """, (rs, rowNum) -> {
            UUID id = rs.getObject("id", UUID.class);
            Timestamp bloqueio = rs.getTimestamp("locked_until");
            return new ContaAutenticada(id, rs.getString("full_name"),
                    rs.getString("email_normalized"), rs.getString("password_hash"),
                    rs.getString("status"), bloqueio == null ? null : bloqueio.toInstant(),
                    buscarPapeis(id), rs.getBoolean("senha_expirada"));
        }, userId);
        return contas.stream().findFirst().orElseThrow(() -> new UsernameNotFoundException("Conta não encontrada"));
    }

    public void criarContaCliente(UUID id, String nome, String email, String senhaHash,
            String versaoTermos, String versaoPrivacidade) {
        criarUsuarioComPapel(id, nome, email, senhaHash, "CLIENTE", null, false,
                versaoTermos, versaoPrivacidade);
    }

    public void criarContaConvidada(UUID id, String nome, String email, String senhaHash, String papel,
            UUID convidadoPor, String versaoTermos, String versaoPrivacidade) {
        criarUsuarioComPapel(id, nome, email, senhaHash, papel, convidadoPor, true,
                versaoTermos, versaoPrivacidade);
    }

    private void criarUsuarioComPapel(UUID id, String nome, String email, String senhaHash, String papel,
            UUID atribuidoPor, boolean emailVerificado, String versaoTermos, String versaoPrivacidade) {
        jdbcTemplate.update("""
                INSERT INTO users (id, full_name, email_normalized)
                VALUES (?, ?, ?)
                """, id, nome, email);
        jdbcTemplate.update("INSERT INTO user_credentials (user_id, password_hash) VALUES (?, ?)", id, senhaHash);
        jdbcTemplate.update("""
                INSERT INTO user_contacts (id, user_id, contact_type, value_normalized, is_primary, verified_at)
                VALUES (?, ?, 'EMAIL', ?, TRUE, CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE NULL END)
                """, UUID.randomUUID(), id, email, emailVerificado);
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_code, assigned_by)
                VALUES (?, ?, ?)
                """, id, papel, atribuidoPor);
        jdbcTemplate.update("""
                INSERT INTO user_terms_acceptances (id, user_id, document_type, document_version)
                VALUES (?, ?, 'TERMS', ?), (?, ?, 'PRIVACY', ?)
                """, UUID.randomUUID(), id, versaoTermos, UUID.randomUUID(), id, versaoPrivacidade);
    }

    public int registrarFalhaDeLogin(String email) {
        return jdbcTemplate.update("""
                UPDATE user_credentials AS c
                   SET failed_login_attempts = CASE
                           WHEN c.locked_until IS NOT NULL AND c.locked_until <= CURRENT_TIMESTAMP THEN 1
                           ELSE LEAST(c.failed_login_attempts + 1, 3)
                       END,
                       locked_until = CASE
                           WHEN c.locked_until IS NOT NULL AND c.locked_until <= CURRENT_TIMESTAMP THEN NULL
                           WHEN c.failed_login_attempts + 1 >= 3
                               THEN CURRENT_TIMESTAMP + INTERVAL '30 minutes'
                           ELSE c.locked_until
                       END,
                       updated_at = CURRENT_TIMESTAMP
                  FROM users u
                 WHERE c.user_id = u.id AND u.email_normalized = ?
                """, email);
    }

    public void zerarFalhasDeLogin(UUID userId) {
        jdbcTemplate.update("""
                UPDATE user_credentials
                   SET failed_login_attempts = 0, locked_until = NULL, updated_at = CURRENT_TIMESTAMP
                 WHERE user_id = ?
                """, userId);
    }

    public Optional<Instant> buscarBloqueio(String email) {
        List<Timestamp> bloqueios = jdbcTemplate.query("""
                SELECT c.locked_until
                  FROM user_credentials c
                  JOIN users u ON u.id = c.user_id
                 WHERE u.email_normalized = ? AND c.locked_until > CURRENT_TIMESTAMP
                """, (rs, rowNum) -> rs.getTimestamp(1), email);
        return bloqueios.stream().findFirst().map(Timestamp::toInstant);
    }

    public boolean emailExiste(String email) {
        Integer quantidade = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email_normalized = ?", Integer.class, email);
        return quantidade != null && quantidade > 0;
    }

    public boolean administradorGlobalExiste() {
        jdbcTemplate.queryForObject("""
                SELECT singleton_id FROM global_auth_settings WHERE singleton_id = 1 FOR UPDATE
                """, Integer.class);
        Integer quantidade = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_roles WHERE role_code = 'ADMIN_GLOBAL'", Integer.class);
        return quantidade != null && quantidade > 0;
    }

    public void criarAdministradorInicial(UUID id, String nome, String email, String senhaHash,
            String versaoTermos, String versaoPrivacidade) {
        criarUsuarioComPapel(id, nome, email, senhaHash, "ADMIN_GLOBAL", null, true,
                versaoTermos, versaoPrivacidade);
    }

    public boolean emailVerificado(UUID userId) {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM user_contacts
                 WHERE user_id = ? AND contact_type = 'EMAIL' AND verified_at IS NOT NULL
                """, Integer.class, userId);
        return quantidade != null && quantidade > 0;
    }

    public void marcarEmailVerificado(UUID userId, String email) {
        jdbcTemplate.update("""
                UPDATE user_contacts SET verified_at = COALESCE(verified_at, CURRENT_TIMESTAMP),
                       updated_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND contact_type = 'EMAIL' AND value_normalized = ?
                """, userId, email);
    }

    public PoliticaSenha buscarPoliticaSenha() {
        return jdbcTemplate.queryForObject("""
                SELECT minimum_password_length, require_uppercase, require_lowercase,
                       require_number, require_special_character, password_expiration_days
                  FROM global_auth_settings WHERE singleton_id = 1
                """, (rs, rowNum) -> new PoliticaSenha(rs.getInt("minimum_password_length"),
                rs.getBoolean("require_uppercase"), rs.getBoolean("require_lowercase"),
                rs.getBoolean("require_number"), rs.getBoolean("require_special_character"),
                rs.getInt("password_expiration_days")));
    }

    public boolean senhaUsadaRecentemente(UUID userId, String senha, PasswordEncoder encoder) {
        return jdbcTemplate.queryForList("""
                SELECT password_hash FROM (
                    SELECT password_hash FROM user_credentials WHERE user_id = ?
                    UNION ALL
                    SELECT password_hash FROM (
                        SELECT password_hash FROM password_history
                         WHERE user_id = ? ORDER BY created_at DESC LIMIT 4
                    ) recentes
                ) hashes
                """, String.class, userId, userId).stream().anyMatch(hash -> encoder.matches(senha, hash));
    }

    public void alterarSenha(UUID userId, String novoHash) {
        jdbcTemplate.update("""
                INSERT INTO password_history (id, user_id, password_hash)
                SELECT ?, user_id, password_hash FROM user_credentials WHERE user_id = ?
                """, UUID.randomUUID(), userId);
        jdbcTemplate.update("""
                UPDATE user_credentials
                   SET password_hash = ?, password_changed_at = CURRENT_TIMESTAMP,
                       failed_login_attempts = 0, locked_until = NULL, updated_at = CURRENT_TIMESTAMP
                 WHERE user_id = ?
                """, novoHash, userId);
    }

    public UUID criarTokenRecuperacao(UUID userId, String tokenHash) {
        jdbcTemplate.update("""
                UPDATE password_reset_tokens SET used_at = CURRENT_TIMESTAMP
                 WHERE user_id = ? AND used_at IS NULL
                """, userId);
        UUID tokenId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO password_reset_tokens (id, user_id, token_sha256, expires_at)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP + INTERVAL '30 minutes')
                """, tokenId, userId, tokenHash);
        return tokenId;
    }

    public Optional<TokenRecuperacao> buscarTokenRecuperacao(String tokenHash) {
        List<TokenRecuperacao> tokens = jdbcTemplate.query("""
                SELECT id, user_id FROM password_reset_tokens
                 WHERE token_sha256 = ? AND used_at IS NULL AND expires_at > CURRENT_TIMESTAMP
                """, (rs, rowNum) -> new TokenRecuperacao(rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class)), tokenHash);
        return tokens.stream().findFirst();
    }

    public boolean consumirTokenRecuperacao(UUID tokenId) {
        return jdbcTemplate.update("""
                UPDATE password_reset_tokens SET used_at = CURRENT_TIMESTAMP
                 WHERE id = ? AND used_at IS NULL AND expires_at > CURRENT_TIMESTAMP
                """, tokenId) == 1;
    }

    public Convite criarConvite(UUID inviteId, String email, String papel, UUID barbershopId,
            String tokenHash, UUID convidadoPor) {
        Integer validade = jdbcTemplate.queryForObject("""
                SELECT invitation_validity_hours FROM global_auth_settings WHERE singleton_id = 1
                """, Integer.class);
        int validadeHoras = validade == null ? 72 : validade;
        jdbcTemplate.update("""
                INSERT INTO invitations (id, email_normalized, role_code, barbershop_id,
                                        token_sha256, invited_by, expires_at)
                VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP + make_interval(hours => ?))
                """, inviteId, email, papel, barbershopId, tokenHash, convidadoPor, validadeHoras);
        return jdbcTemplate.queryForObject("SELECT expires_at FROM invitations WHERE id = ?",
                (rs, rowNum) -> new Convite(inviteId, email, papel, barbershopId,
                        rs.getTimestamp(1).toInstant(), convidadoPor), inviteId);
    }

    public Optional<Convite> buscarConvite(String tokenHash) {
        List<Convite> convites = jdbcTemplate.query("""
                SELECT id, email_normalized, role_code, barbershop_id, expires_at, invited_by
                  FROM invitations
                 WHERE token_sha256 = ? AND accepted_at IS NULL AND revoked_at IS NULL
                   AND expires_at > CURRENT_TIMESTAMP
                """, (rs, rowNum) -> new Convite(rs.getObject("id", UUID.class),
                rs.getString("email_normalized"), rs.getString("role_code"),
                rs.getObject("barbershop_id", UUID.class), rs.getTimestamp("expires_at").toInstant(),
                rs.getObject("invited_by", UUID.class)), tokenHash);
        return convites.stream().findFirst();
    }

    public boolean aceitarConvite(UUID inviteId) {
        return jdbcTemplate.update("""
                UPDATE invitations SET accepted_at = CURRENT_TIMESTAMP
                 WHERE id = ? AND accepted_at IS NULL AND revoked_at IS NULL
                   AND expires_at > CURRENT_TIMESTAMP
                """, inviteId) == 1;
    }

    public void adicionarPapel(UUID userId, String papel, UUID convidadoPor) {
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_code, assigned_by)
                VALUES (?, ?, ?)
                """, userId, papel, convidadoPor);
    }

    public record TokenRecuperacao(UUID id, UUID userId) {
    }

    public record Convite(UUID id, String email, String papel, UUID barbershopId,
            java.time.Instant expiraEm, UUID convidadoPor) {
    }

    private List<String> buscarPapeis(UUID userId) {
        return jdbcTemplate.queryForList("SELECT role_code FROM user_roles WHERE user_id = ? ORDER BY role_code",
                String.class, userId);
    }

    public record PoliticaSenha(int tamanhoMinimo, boolean exigeMaiuscula, boolean exigeMinuscula,
            boolean exigeNumero, boolean exigeEspecial, int validadeDias) {
    }
}
