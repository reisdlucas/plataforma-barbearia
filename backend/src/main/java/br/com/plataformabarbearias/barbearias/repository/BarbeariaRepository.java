package br.com.plataformabarbearias.barbearias.repository;

import br.com.plataformabarbearias.autenticacao.service.ConviteAceitoEvent;
import br.com.plataformabarbearias.barbearias.entity.Barbeiro;
import br.com.plataformabarbearias.barbearias.entity.Barbearia;
import br.com.plataformabarbearias.barbearias.service.CpfProtector.CpfProtegido;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BarbeariaRepository {

    private final JdbcTemplate jdbcTemplate;

    public BarbeariaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void criar(Barbearia barbearia) {
        jdbcTemplate.update("""
                INSERT INTO barbershops
                    (id, legal_name, cnpj_normalized, public_phone, public_email, postal_code, street,
                     street_number, address_complement, neighborhood, city, state_code, timezone,
                     status, created_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)
                """, barbearia.id(), barbearia.nome(), barbearia.cnpj(), barbearia.telefone(), barbearia.email(),
                barbearia.cep(), barbearia.logradouro(), barbearia.numero(), barbearia.complemento(),
                barbearia.bairro(), barbearia.cidade(), barbearia.uf(), barbearia.fusoHorario(),
                barbearia.criadoPor());
    }

    public Optional<Barbearia> buscar(UUID id) {
        List<Barbearia> barbearias = jdbcTemplate.query("""
                SELECT id, legal_name, cnpj_normalized, public_phone, public_email, postal_code, street,
                       street_number, address_complement, neighborhood, city, state_code, timezone,
                       public_description, whatsapp_phone, website_url, instagram_url, facebook_url,
                       status, created_by
                  FROM barbershops
                 WHERE id = ?
                """, this::mapearBarbearia, id);
        return barbearias.stream().findFirst();
    }

    public Optional<Barbearia> buscarPublica(UUID id) {
        return jdbcTemplate.query("""
                SELECT id, legal_name, cnpj_normalized, public_phone, public_email, postal_code, street,
                       street_number, address_complement, neighborhood, city, state_code, timezone,
                       public_description, whatsapp_phone, website_url, instagram_url, facebook_url,
                       status, created_by
                  FROM barbershops
                 WHERE id = ? AND status = 'ACTIVE'
                """, this::mapearBarbearia, id).stream().findFirst();
    }

    public List<Barbearia> listar(int limite, int deslocamento) {
        return jdbcTemplate.query("""
                SELECT id, legal_name, cnpj_normalized, public_phone, public_email, postal_code, street,
                       street_number, address_complement, neighborhood, city, state_code, timezone,
                       public_description, whatsapp_phone, website_url, instagram_url, facebook_url,
                       status, created_by
                  FROM barbershops
                 ORDER BY created_at DESC, id
                 LIMIT ? OFFSET ?
                """, this::mapearBarbearia, limite, deslocamento);
    }

    public long contar() {
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM barbershops", Long.class);
        return total == null ? 0 : total;
    }

    public void atualizar(Barbearia barbearia) {
        jdbcTemplate.update("""
                UPDATE barbershops
                   SET legal_name = ?, cnpj_normalized = ?, public_phone = ?, public_email = ?,
                       postal_code = ?, street = ?, street_number = ?, address_complement = ?,
                       neighborhood = ?, city = ?, state_code = ?, timezone = ?, public_description = ?,
                       whatsapp_phone = ?, website_url = ?, instagram_url = ?, facebook_url = ?,
                       updated_at = CURRENT_TIMESTAMP
                 WHERE id = ?
                """, barbearia.nome(), barbearia.cnpj(), barbearia.telefone(), barbearia.email(),
                barbearia.cep(), barbearia.logradouro(), barbearia.numero(), barbearia.complemento(),
                barbearia.bairro(), barbearia.cidade(), barbearia.uf(), barbearia.fusoHorario(),
                barbearia.descricaoPublica(), barbearia.whatsapp(), barbearia.site(),
                barbearia.instagram(), barbearia.facebook(), barbearia.id());
    }

    public void alterarStatus(UUID id, String status) {
        jdbcTemplate.update("UPDATE barbershops SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                status, id);
    }

    public boolean gerenteVinculado(UUID barbershopId, UUID userId) {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM barbershop_memberships
                 WHERE barbershop_id = ? AND user_id = ? AND role_code = 'GERENTE' AND status = 'ACTIVE'
                """, Integer.class, barbershopId, userId);
        return quantidade != null && quantidade == 1;
    }

    public boolean cpfEmUso(String fingerprint) {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM barbershop_memberships
                      WHERE role_code = 'GERENTE' AND status = 'ACTIVE' AND cpf_fingerprint = ?)
                    +
                    (SELECT COUNT(*) FROM barbershop_member_invitations
                      WHERE role_code = 'GERENTE' AND accepted_at IS NULL AND cpf_fingerprint = ?)
                """, Integer.class, fingerprint, fingerprint);
        return quantidade != null && quantidade > 0;
    }

    public boolean profissionalAtivoEmOutraBarbearia(UUID userId) {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM barbershop_memberships
                 WHERE user_id = ? AND role_code = 'BARBEIRO' AND status = 'ACTIVE'
                """, Integer.class, userId);
        return quantidade != null && quantidade > 0;
    }

    public void criarConviteMembro(UUID invitationId, UUID barbershopId, String role,
            String name, String phone, CpfProtegido cpf) {
        jdbcTemplate.update("""
                INSERT INTO barbershop_member_invitations
                    (invitation_id, barbershop_id, role_code, full_name, phone_normalized,
                     cpf_ciphertext, cpf_fingerprint)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, invitationId, barbershopId, role, name, phone,
                cpf == null ? null : cpf.cifrado(), cpf == null ? null : cpf.fingerprint());
    }

    public void aceitarConviteMembro(ConviteAceitoEvent evento) {
        List<ConviteMembro> convites = jdbcTemplate.query("""
                SELECT invitation_id, barbershop_id, role_code, full_name, phone_normalized,
                       cpf_ciphertext, cpf_fingerprint
                  FROM barbershop_member_invitations
                 WHERE invitation_id = ? AND accepted_at IS NULL
                """, (rs, rowNum) -> new ConviteMembro(rs.getObject("invitation_id", UUID.class),
                rs.getObject("barbershop_id", UUID.class), rs.getString("role_code"),
                rs.getString("full_name"), rs.getString("phone_normalized"), rs.getBytes("cpf_ciphertext"),
                rs.getString("cpf_fingerprint")), evento.invitationId());
        ConviteMembro convite = convites.stream().findFirst().orElse(null);
        if (convite == null || !convite.barbershopId().equals(evento.barbershopId())
                || !convite.role().equals(evento.role()) || !convite.fullName().equals(evento.invitedName())) {
            throw new IllegalStateException("Os dados do convite de equipe não correspondem ao convite aceito");
        }
        if ("BARBEIRO".equals(convite.role()) && profissionalAtivoEmOutraBarbearia(evento.userId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT,
                    "O barbeiro já possui um vínculo ativo com uma barbearia");
        }
        if ("GERENTE".equals(convite.role())) {
            encerrarGerentesAtivos(convite.barbershopId(), evento.invitedBy());
        }
        jdbcTemplate.update("""
                INSERT INTO barbershop_memberships
                    (id, barbershop_id, user_id, role_code, status, cpf_ciphertext, cpf_fingerprint,
                     phone_normalized, invited_by)
                VALUES (?, ?, ?, ?, 'ACTIVE', ?, ?, ?, ?)
                """, UUID.randomUUID(), convite.barbershopId(), evento.userId(), convite.role(),
                convite.cpfCifrado(), convite.cpfFingerprint(), convite.phone(), evento.invitedBy());
        if ("BARBEIRO".equals(convite.role())) {
            jdbcTemplate.update("""
                    INSERT INTO barbershop_professionals (id, barbershop_id, user_id, display_name)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT (barbershop_id, user_id) DO UPDATE
                       SET display_name = EXCLUDED.display_name, status = 'ACTIVE', updated_at = CURRENT_TIMESTAMP
                    """, UUID.randomUUID(), convite.barbershopId(), evento.userId(), convite.fullName());
        } else {
            jdbcTemplate.update("""
                    UPDATE barbershops SET status = 'ACTIVE', updated_at = CURRENT_TIMESTAMP
                     WHERE id = ? AND status = 'PENDING'
                    """, convite.barbershopId());
        }
        jdbcTemplate.update("UPDATE barbershop_member_invitations "
                + "SET accepted_at = CURRENT_TIMESTAMP, full_name = NULL, phone_normalized = NULL, "
                + "cpf_ciphertext = NULL, cpf_fingerprint = NULL "
                + "WHERE invitation_id = ? AND accepted_at IS NULL", convite.invitationId());
    }

    public List<Barbeiro> listarBarbeiros(UUID barbershopId, boolean incluirInativos) {
        return jdbcTemplate.query("""
                SELECT p.id, p.user_id, p.display_name, u.email_normalized, m.phone_normalized,
                       p.biography, p.photo_url, p.status
                  FROM barbershop_professionals p
                  JOIN users u ON u.id = p.user_id
                  JOIN barbershop_memberships m
                    ON m.barbershop_id = p.barbershop_id AND m.user_id = p.user_id
                   AND m.role_code = 'BARBEIRO'
                 WHERE p.barbershop_id = ? AND (? OR p.status = 'ACTIVE')
                 ORDER BY p.display_name, p.id
                """, (rs, rowNum) -> mapearBarbeiro(rs), barbershopId, incluirInativos);
    }

    public Optional<Barbeiro> buscarBarbeiro(UUID barbershopId, UUID professionalId) {
        return jdbcTemplate.query("""
                SELECT p.id, p.user_id, p.display_name, u.email_normalized, m.phone_normalized,
                       p.biography, p.photo_url, p.status
                  FROM barbershop_professionals p
                  JOIN users u ON u.id = p.user_id
                  JOIN barbershop_memberships m
                    ON m.barbershop_id = p.barbershop_id AND m.user_id = p.user_id
                   AND m.role_code = 'BARBEIRO'
                 WHERE p.barbershop_id = ? AND p.id = ?
                """, (rs, rowNum) -> mapearBarbeiro(rs), barbershopId, professionalId).stream().findFirst();
    }

    public int atualizarPerfilBarbeiro(UUID barbershopId, UUID professionalId,
            String name, String biography, String photoUrl) {
        return jdbcTemplate.update("""
                UPDATE barbershop_professionals
                   SET display_name = ?, biography = ?, photo_url = ?, updated_at = CURRENT_TIMESTAMP
                 WHERE barbershop_id = ? AND id = ? AND status = 'ACTIVE'
                """, name, biography, photoUrl, barbershopId, professionalId);
    }

    public int alterarStatusBarbeiro(UUID barbershopId, UUID professionalId, UUID actorId, boolean ativo) {
        Barbeiro barbeiro = buscarBarbeiro(barbershopId, professionalId).orElse(null);
        if (barbeiro == null) {
            return 0;
        }
        String status = ativo ? "ACTIVE" : "INACTIVE";
        if (!ativo) {
            jdbcTemplate.update("""
                    UPDATE barbershop_memberships
                       SET status = 'INACTIVE', ends_at = CURRENT_TIMESTAMP, ended_by = ?,
                           updated_at = CURRENT_TIMESTAMP
                     WHERE barbershop_id = ? AND user_id = ? AND role_code = 'BARBEIRO' AND status = 'ACTIVE'
                    """, actorId, barbershopId, barbeiro.usuarioId());
        } else {
            jdbcTemplate.update("""
                    UPDATE barbershop_memberships
                       SET status = 'ACTIVE', starts_at = CURRENT_TIMESTAMP, ends_at = NULL, ended_by = NULL,
                           updated_at = CURRENT_TIMESTAMP
                     WHERE barbershop_id = ? AND user_id = ? AND role_code = 'BARBEIRO' AND status = 'INACTIVE'
                       AND id = (SELECT id FROM barbershop_memberships
                                  WHERE barbershop_id = ? AND user_id = ? AND role_code = 'BARBEIRO'
                                    AND status = 'INACTIVE'
                                  ORDER BY ends_at DESC, id DESC LIMIT 1)
                    """, barbershopId, barbeiro.usuarioId(), barbershopId, barbeiro.usuarioId());
        }
        return jdbcTemplate.update("""
                UPDATE barbershop_professionals SET status = ?, updated_at = CURRENT_TIMESTAMP
                 WHERE barbershop_id = ? AND id = ?
                """, status, barbershopId, professionalId);
    }

    private void encerrarGerentesAtivos(UUID barbershopId, UUID endedBy) {
        jdbcTemplate.update("""
                UPDATE barbershop_memberships
                   SET status = 'INACTIVE', ends_at = CURRENT_TIMESTAMP, ended_by = ?,
                       updated_at = CURRENT_TIMESTAMP
                 WHERE barbershop_id = ? AND role_code = 'GERENTE' AND status = 'ACTIVE'
                """, endedBy, barbershopId);
    }

    private Barbearia mapearBarbearia(ResultSet rs, int rowNum) throws SQLException {
        return new Barbearia(rs.getObject("id", UUID.class), rs.getString("legal_name"),
                rs.getString("cnpj_normalized"), rs.getString("public_phone"), rs.getString("public_email"),
                rs.getString("postal_code"), rs.getString("street"), rs.getString("street_number"),
                rs.getString("address_complement"), rs.getString("neighborhood"), rs.getString("city"),
                rs.getString("state_code"), rs.getString("timezone"), rs.getString("public_description"),
                rs.getString("whatsapp_phone"), rs.getString("website_url"), rs.getString("instagram_url"),
                rs.getString("facebook_url"), rs.getString("status"), rs.getObject("created_by", UUID.class));
    }

    private Barbeiro mapearBarbeiro(ResultSet rs) throws SQLException {
        return new Barbeiro(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                rs.getString("display_name"), rs.getString("email_normalized"), rs.getString("phone_normalized"),
                rs.getString("biography"), rs.getString("photo_url"), rs.getString("status"));
    }

    public record ConviteMembro(UUID invitationId, UUID barbershopId, String role, String fullName,
            String phone, byte[] cpfCifrado, String cpfFingerprint) {
    }
}
