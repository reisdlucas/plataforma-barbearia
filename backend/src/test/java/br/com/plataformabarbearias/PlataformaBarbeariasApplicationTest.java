package br.com.plataformabarbearias;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import br.com.plataformabarbearias.autenticacao.service.EmailTransacional;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@AutoConfigureMockMvc
@Import(PlataformaBarbeariasApplicationTest.EmailFalsoConfiguration.class)
class PlataformaBarbeariasApplicationTest {

    private static final AtomicInteger PROXIMO_IP = new AtomicInteger();
    private String ipDoTeste;

    @BeforeEach
    void prepararEnderecoDeOrigemIsolado() {
        ipDoTeste = "192.0.2." + (PROXIMO_IP.incrementAndGet() % 254 + 1);
    }

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("AUTH_ENCRYPTION_KEY_BASE64", () -> Base64.getEncoder().encodeToString(new byte[32]));
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailFalso emailFalso;

    @Test
    void identityMigrationCreatesRolesAndDefaultAuthenticationPolicy() {
        Integer roleCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles", Integer.class);
        Integer policyCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM global_auth_settings", Integer.class);

        assertThat(roleCount).isEqualTo(4);
        assertThat(policyCount).isEqualTo(1);
    }

    @Test
    void errosDeValidacaoRetornamProblemaSemRepetirDadosDeEntrada() throws Exception {
        MvcResult resposta = mockMvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Cliente de Teste","email":"nao-e-email","senha":"SenhaInvalida",
                                 "versaoTermos":"1.0","versaoPrivacidade":"1.0"}
                                """))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(resposta.getResponse().getContentType()).contains("application/problem+json");
        JsonNode problema = ler(resposta);
        assertThat(problema.get("status").asInt()).isEqualTo(400);
        assertThat(problema.get("erros").get(0).get("campo").asText()).isEqualTo("email");
        assertThat(resposta.getResponse().getContentAsString()).doesNotContain("nao-e-email");
    }

    @Test
    void clientePodeCadastrarEntrarEConsultarSessao() throws Exception {
        String email = "cliente-" + java.util.UUID.randomUUID() + "@example.invalid";
        String senha = "Barbearia!Segura2026";
        mockMvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Cliente de Teste","email":"%s","senha":"%s",
                                 "versaoTermos":"1.0","versaoPrivacidade":"1.0"}
                                """.formatted(email, senha)))
                .andExpect(status().isCreated());

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login").with(csrf()).with(this::definirIpDoTeste)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","senha":"%s"}
                                """.formatted(email, senha)))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(session).isNotNull();
        MockHttpSession outraSessao = (MockHttpSession) entrar(email, senha).getRequest().getSession(false);
        assertThat(outraSessao).isNotNull();
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isOk());
        assertThat(session.getMaxInactiveInterval()).isEqualTo(-1);
        mockMvc.perform(post("/api/v1/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/auth/me").session(outraSessao))
                .andExpect(status().isOk());
    }

    @Test
    void terceiraTentativaIncorretaBloqueiaContaPorTrintaMinutos() throws Exception {
        String email = "bloqueio-" + java.util.UUID.randomUUID() + "@example.invalid";
        String senha = "Barbearia!Segura2026";
        mockMvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Cliente de Teste","email":"%s","senha":"%s",
                                 "versaoTermos":"1.0","versaoPrivacidade":"1.0"}
                                """.formatted(email, senha)))
                .andExpect(status().isCreated());
        jdbcTemplate.update("UPDATE user_contacts SET verified_at = CURRENT_TIMESTAMP WHERE value_normalized = ?",
                email);

        for (int tentativa = 1; tentativa <= 3; tentativa++) {
            MockHttpServletRequestBuilder requisicao = post("/api/v1/auth/login").with(csrf())
                    .with(this::definirIpDoTeste)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"email":"%s","senha":"Senha!Incorreta2026"}
                            """.formatted(email));
            mockMvc.perform(requisicao)
                    .andExpect(tentativa == 3 ? status().isLocked() : status().isUnauthorized());
        }
        assertThat(usuarioAutenticadoEmailBloqueado(email)).isTrue();
        assertThat(emailFalso.alertasBloqueio()).isEqualTo(1);
    }

    @Test
    void senhaExpiradaRestringeAContaAConsultaEAlteracaoDeSenha() throws Exception {
        String email = "expirada-" + java.util.UUID.randomUUID() + "@example.invalid";
        String senha = "Barbearia!Segura2026";
        mockMvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"nome\":\"Cliente de Teste\",\"email\":\"%s\",\"senha\":\"%s\","
                                + "\"versaoTermos\":\"1.0\",\"versaoPrivacidade\":\"1.0\"}")
                                        .formatted(email, senha)))
                .andExpect(status().isCreated());
        jdbcTemplate.update("UPDATE user_contacts SET verified_at = CURRENT_TIMESTAMP WHERE value_normalized = ?",
                email);
        jdbcTemplate.update("UPDATE user_credentials SET password_changed_at = CURRENT_TIMESTAMP - INTERVAL '100 days' "
                + "WHERE user_id = (SELECT id FROM users WHERE email_normalized = ?)", email);

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login").with(csrf()).with(this::definirIpDoTeste)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha)))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mockMvc.perform(get("/api/v1/auth/me").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/sessions").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/auth/password/change").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senhaAtual\":\"%s\",\"novaSenha\":\"Nova!Senha2026Segura\"}"
                                .formatted(senha)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/auth/sessions").session(session)).andExpect(status().isOk());
        assertThat(emailFalso.alertasAlteracaoSenha()).isGreaterThanOrEqualTo(1);
    }

    private boolean usuarioAutenticadoEmailBloqueado(String email) {
        Integer bloqueios = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM users u JOIN user_credentials c ON c.user_id = u.id
                 WHERE u.email_normalized = ? AND c.failed_login_attempts = 3 AND c.locked_until > CURRENT_TIMESTAMP
                """, Integer.class, email);
        return bloqueios != null && bloqueios == 1;
    }

    @Test
    void administradorConfiguraTotpEUsaCodigoDeRecuperacaoUmaUnicaVez() throws Exception {
        String email = "admin-" + UUID.randomUUID() + "@example.invalid";
        String senha = "Barbearia!Segura2026";
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO users (id, full_name, email_normalized) VALUES (?, ?, ?)",
                id, "Admin de Teste", email);
        jdbcTemplate.update("INSERT INTO user_credentials (user_id, password_hash) VALUES (?, ?)",
                id, passwordEncoder.encode(senha));
        jdbcTemplate.update("INSERT INTO user_contacts (id, user_id, contact_type, value_normalized, "
                        + "is_primary, verified_at) VALUES (?, ?, 'EMAIL', ?, TRUE, CURRENT_TIMESTAMP)",
                UUID.randomUUID(), id, email);
        jdbcTemplate.update("INSERT INTO user_roles (user_id, role_code) VALUES (?, 'ADMIN_GLOBAL')", id);

        String desafio = ler(mockMvc.perform(post("/api/v1/auth/login").with(csrf()).with(this::definirIpDoTeste)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha)))
                .andExpect(status().isOk()).andReturn()).get("tokenDesafio").asText();
        JsonNode inicio = ler(mockMvc.perform(post("/api/v1/auth/mfa/totp/enroll").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\"}".formatted(desafio)))
                .andExpect(status().isOk()).andReturn());
        JsonNode autenticado = ler(mockMvc.perform(post("/api/v1/auth/mfa/totp/confirm").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\",\"codigo\":\"%s\"}"
                                .formatted(desafio, gerarTotp(inicio.get("segredo").asText()))))
                .andExpect(status().isOk()).andReturn());
        assertThat(autenticado.get("codigosRecuperacao").size()).isEqualTo(10);
        String codigoRecuperacao = autenticado.get("codigosRecuperacao").get(0).asText();

        String novoDesafio = ler(mockMvc.perform(post("/api/v1/auth/login").with(csrf()).with(this::definirIpDoTeste)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha)))
                .andExpect(status().isOk()).andReturn()).get("tokenDesafio").asText();
        MvcResult verificacao = mockMvc.perform(post("/api/v1/auth/mfa/verify").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\",\"codigoRecuperacao\":\"%s\"}"
                                .formatted(novoDesafio, codigoRecuperacao)))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession sessaoAdmin = (MockHttpSession) verificacao.getRequest().getSession(false);
        String emailConvidado = "convidado-" + UUID.randomUUID() + "@example.invalid";
        mockMvc.perform(post("/api/v1/auth/invitations").session(sessaoAdmin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"papel\":\"ADMIN_GLOBAL\"}"
                                .formatted(emailConvidado)))
                .andExpect(status().isCreated());
        String convite = emailFalso.tokenConvite(emailConvidado);
        mockMvc.perform(post("/api/v1/auth/invitations/accept").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"token\":\"%s\",\"nome\":\"Admin Convidado\","
                                + "\"senha\":\"Barbearia!Segura2026\",\"versaoTermos\":\"1.0\","
                                + "\"versaoPrivacidade\":\"1.0\"}").formatted(convite)))
                .andExpect(status().isNoContent());
        Integer adminConvidado = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM users u JOIN user_roles r ON r.user_id = u.id
                 WHERE u.email_normalized = ? AND r.role_code = 'ADMIN_GLOBAL'
                """, Integer.class, emailConvidado);
        assertThat(adminConvidado).isEqualTo(1);

        String desafioComCodigoReutilizado = ler(mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .with(this::definirIpDoTeste)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha)))
                .andExpect(status().isOk()).andReturn()).get("tokenDesafio").asText();
        mockMvc.perform(post("/api/v1/auth/mfa/verify").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\",\"codigoRecuperacao\":\"%s\"}"
                                .formatted(desafioComCodigoReutilizado, codigoRecuperacao)))
                .andExpect(status().isUnauthorized());
        Integer tentativas = jdbcTemplate.queryForObject("""
                SELECT failed_attempts FROM mfa_login_challenges
                 WHERE user_id = (SELECT id FROM users WHERE email_normalized = ?)
                 ORDER BY created_at DESC LIMIT 1
                """, Integer.class, email);
        assertThat(tentativas).isEqualTo(1);
    }

    @Test
    void administradorPodeConfigurarMfaPorEmailEContadoresDeFalhaPersistem() throws Exception {
        String email = criarAdminComEmailVerificado();
        String senha = "Barbearia!Segura2026";
        String desafio = ler(entrar(email, senha)).get("tokenDesafio").asText();
        mockMvc.perform(post("/api/v1/auth/mfa/email/enroll").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\"}".formatted(desafio)))
                .andExpect(status().isAccepted());
        String codigoConfiguracao = emailFalso.codigoMfa(email);
        mockMvc.perform(post("/api/v1/auth/mfa/email/confirm").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\",\"codigo\":\"%s\"}"
                                .formatted(desafio, codigoConfiguracao)))
                .andExpect(status().isOk());

        String desafioLogin = ler(entrar(email, senha)).get("tokenDesafio").asText();
        String codigoLogin = emailFalso.codigoMfa(email);
        mockMvc.perform(post("/api/v1/auth/mfa/verify").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\",\"metodo\":\"EMAIL\",\"codigo\":\"%s\"}"
                                .formatted(desafioLogin, codigoLogin)))
                .andExpect(status().isOk());

        String desafioComFalhas = ler(entrar(email, senha)).get("tokenDesafio").asText();
        String codigoInvalido = "000000".equals(emailFalso.codigoMfa(email)) ? "000001" : "000000";
        for (int tentativa = 0; tentativa < 3; tentativa++) {
            mockMvc.perform(post("/api/v1/auth/mfa/verify").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"tokenDesafio\":\"%s\",\"metodo\":\"EMAIL\",\"codigo\":\"%s\"}"
                                    .formatted(desafioComFalhas, codigoInvalido)))
                    .andExpect(status().isUnauthorized());
        }
        Integer tentativas = jdbcTemplate.queryForObject("""
                SELECT failed_attempts FROM mfa_login_challenges
                 WHERE user_id = (SELECT id FROM users WHERE email_normalized = ?)
                 ORDER BY created_at DESC LIMIT 1
                """, Integer.class, email);
        assertThat(tentativas).isEqualTo(3);
    }

    @Test
    void recuperacaoDeSenhaExigeEmailVerificadoERevogaSessoesAtivas() throws Exception {
        String email = "recuperacao-" + UUID.randomUUID() + "@example.invalid";
        String senha = "Barbearia!Segura2026";
        mockMvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"nome\":\"Cliente de Teste\",\"email\":\"%s\",\"senha\":\"%s\","
                                + "\"versaoTermos\":\"1.0\",\"versaoPrivacidade\":\"1.0\"}")
                                .formatted(email, senha)))
                .andExpect(status().isCreated());
        jdbcTemplate.update("UPDATE user_contacts SET verified_at = CURRENT_TIMESTAMP WHERE value_normalized = ?", email);
        MockHttpSession session = (MockHttpSession) entrar(email, senha).getRequest().getSession(false);

        mockMvc.perform(post("/api/v1/auth/password/recovery").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\"}".formatted(email)))
                .andExpect(status().isAccepted());
        String token = emailFalso.tokenRecuperacao(email);
        Integer tokenSalvoComoHash = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM password_reset_tokens
                 WHERE token_sha256 <> ? AND user_id = (SELECT id FROM users WHERE email_normalized = ?)
                """, Integer.class, token, email);
        assertThat(tokenSalvoComoHash).isEqualTo(1);
        mockMvc.perform(post("/api/v1/auth/password/reset").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"novaSenha\":\"Nova!Senha2026Segura\"}"
                                .formatted(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/auth/me").session(session)).andExpect(status().isUnauthorized());
        entrar(email, "Nova!Senha2026Segura");
        mockMvc.perform(post("/api/v1/auth/password/reset").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"novaSenha\":\"Outra!Senha2026Segura\"}"
                                .formatted(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void clientePodeHabilitarMfaOpcionalEmSessaoAutenticada() throws Exception {
        String email = "mfa-opcional-" + UUID.randomUUID() + "@example.invalid";
        String senha = "Barbearia!Segura2026";
        mockMvc.perform(post("/api/v1/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"nome\":\"Cliente de Teste\",\"email\":\"%s\",\"senha\":\"%s\","
                                + "\"versaoTermos\":\"1.0\",\"versaoPrivacidade\":\"1.0\"}")
                                .formatted(email, senha)))
                .andExpect(status().isCreated());
        MockHttpSession sessao = (MockHttpSession) entrar(email, senha).getRequest().getSession(false);
        JsonNode desafio = ler(mockMvc.perform(post("/api/v1/auth/mfa/enrollment-challenge")
                        .session(sessao).with(csrf()))
                .andExpect(status().isOk()).andReturn());
        String tokenDesafio = desafio.get("tokenDesafio").asText();
        JsonNode inicio = ler(mockMvc.perform(post("/api/v1/auth/mfa/totp/enroll").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\"}".formatted(tokenDesafio)))
                .andExpect(status().isOk()).andReturn());
        JsonNode confirmado = ler(mockMvc.perform(post("/api/v1/auth/mfa/totp/confirm").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\",\"codigo\":\"%s\"}"
                                .formatted(tokenDesafio, gerarTotp(inicio.get("segredo").asText()))))
                .andExpect(status().isOk()).andReturn());
        assertThat(confirmado.get("codigosRecuperacao").size()).isEqualTo(10);
    }

    @Test
    void barbeariasConvitesEquipeEPerfisRespeitamEscopoDoTenant() throws Exception {
        String adminEmail = criarAdminComEmailVerificado();
        MockHttpSession adminSessao = autenticarComTotp(adminEmail, "Barbearia!Segura2026");

        JsonNode primeira = criarBarbearia(adminSessao, "Barbearia QA Um", "gerente-um@example.invalid", "Gerente Um");
        JsonNode segunda = criarBarbearia(adminSessao, "Barbearia QA Dois", "gerente-dois@example.invalid",
                "Gerente Dois");
        UUID primeiraId = UUID.fromString(primeira.get("barbearia").get("id").asText());
        UUID segundaId = UUID.fromString(segunda.get("barbearia").get("id").asText());

        assertThat(primeira.get("barbearia").get("status").asText()).isEqualTo("PENDING");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM barbershop_memberships", Integer.class))
                .isZero();

        aceitarConvite(emailFalso.tokenConvite("gerente-um@example.invalid"), "Gerente Um");
        aceitarConvite(emailFalso.tokenConvite("gerente-dois@example.invalid"), "Gerente Dois");
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM barbershops WHERE id = ?", String.class,
                primeiraId)).isEqualTo("ACTIVE");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM barbershop_memberships "
                + "WHERE role_code = 'GERENTE' AND status = 'ACTIVE'", Integer.class)).isEqualTo(2);

        MockHttpSession primeiraSessao = autenticarComTotp("gerente-um@example.invalid", "Gerente!Segura2026");
        MockHttpSession segundaSessao = autenticarComTotp("gerente-dois@example.invalid", "Gerente!Segura2026");
        mockMvc.perform(get("/api/v1/barbershops/" + primeiraId).session(primeiraSessao))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/barbershops/" + segundaId).session(primeiraSessao))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/barbershops/" + primeiraId).session(segundaSessao))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/barbershops/" + primeiraId).with(csrf()).session(primeiraSessao)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Barbearia QA Um","cnpj":null,"telefone":"+550000000001",
                                 "email":null,"cep":"00000000","logradouro":"Rua de Teste",
                                 "numero":"1","complemento":null,"bairro":"Centro",
                                 "cidade":"Cidade QA","uf":"SP","fusoHorario":"America/Sao_Paulo",
                                 "descricaoPublica":"Perfil público de teste","whatsapp":"+550000000002",
                                 "site":"https://example.invalid","instagram":null,"facebook":null}
                                """))
                .andExpect(status().isOk());
        JsonNode perfilPublico = ler(mockMvc.perform(get("/api/v1/public/barbershops/" + primeiraId))
                .andExpect(status().isOk()).andReturn());
        assertThat(perfilPublico.get("descricaoPublica").asText()).isEqualTo("Perfil público de teste");

        mockMvc.perform(post("/api/v1/barbershops/" + primeiraId + "/barbers").with(csrf())
                        .session(primeiraSessao).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Barbeiro QA","email":"barbeiro@example.invalid",
                                 "telefone":"+550000000003"}
                                """))
                .andExpect(status().isAccepted());
        aceitarConvite(emailFalso.tokenConvite("barbeiro@example.invalid"), "Barbeiro QA");

        JsonNode barbeiros = ler(mockMvc.perform(get("/api/v1/barbershops/" + primeiraId + "/barbers")
                        .session(primeiraSessao)).andExpect(status().isOk()).andReturn());
        assertThat(barbeiros).hasSize(1);
        assertThat(barbeiros.get(0).get("nome").asText()).isEqualTo("Barbeiro QA");
        mockMvc.perform(get("/api/v1/barbershops/" + segundaId + "/barbers").session(primeiraSessao))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/barbershops/" + segundaId + "/status").with(csrf()).session(adminSessao)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/public/barbershops/" + segundaId)).andExpect(status().isNotFound());
        assertThat(emailFalso.tokenConvite("gerente-um@example.invalid")).isNotBlank();
    }

    private JsonNode criarBarbearia(MockHttpSession adminSessao, String nome, String gerenteEmail,
            String gerenteNome) throws Exception {
        String cnpj = String.format(java.util.Locale.ROOT, "%014d",
                Math.floorMod(UUID.randomUUID().getLeastSignificantBits(), 100_000_000_000_000L));
        String corpo = """
                {"nome":"%s","cnpj":"%s","telefone":"+550000000010","email":null,
                 "cep":"00000000","logradouro":"Rua de Teste","numero":"1","complemento":null,
                 "bairro":"Centro QA","cidade":"Cidade QA","uf":"sp",
                 "fusoHorario":"America/Sao_Paulo",
                 "gerente":{"nome":"%s","cpf":"%s","telefone":"+550000000011","email":"%s"}}
                """.formatted(nome, cnpj, gerenteNome, gerarCpfSintetico(), gerenteEmail);
        return ler(mockMvc.perform(post("/api/v1/barbershops").with(csrf()).session(adminSessao)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated()).andReturn());
    }

    private MockHttpSession autenticarComTotp(String email, String senha) throws Exception {
        JsonNode desafio = ler(entrar(email, senha));
        String token = desafio.get("tokenDesafio").asText();
        JsonNode inicio = ler(mockMvc.perform(post("/api/v1/auth/mfa/totp/enroll").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\"}".formatted(token)))
                .andExpect(status().isOk()).andReturn());
        MvcResult resultado = mockMvc.perform(post("/api/v1/auth/mfa/totp/confirm").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenDesafio\":\"%s\",\"codigo\":\"%s\"}"
                                .formatted(token, gerarTotp(inicio.get("segredo").asText()))))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }

    private void aceitarConvite(String token, String nome) throws Exception {
        mockMvc.perform(post("/api/v1/auth/invitations/accept").with(csrf()).with(this::definirIpDoTeste)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","nome":"%s","senha":"Gerente!Segura2026",
                                 "versaoTermos":"termos-qa-v1","versaoPrivacidade":"privacidade-qa-v1"}
                                """.formatted(token, nome)))
                .andExpect(status().isNoContent());
    }

    private String gerarCpfSintetico() {
        java.security.SecureRandom aleatorio = new java.security.SecureRandom();
        StringBuilder digitosBase = new StringBuilder();
        for (int indice = 0; indice < 9; indice++) {
            digitosBase.append(aleatorio.nextInt(10));
        }
        String base = digitosBase.toString();
        while (base.chars().distinct().count() == 1) {
            digitosBase.setLength(0);
            for (int indice = 0; indice < 9; indice++) {
                digitosBase.append(aleatorio.nextInt(10));
            }
            base = digitosBase.toString();
        }
        StringBuilder cpf = new StringBuilder(base);
        int soma = 0;
        for (int indice = 0; indice < 9; indice++) {
            soma += (base.charAt(indice) - '0') * (10 - indice);
        }
        int resto = soma % 11;
        cpf.append(resto < 2 ? 0 : 11 - resto);
        soma = 0;
        for (int indice = 0; indice < 10; indice++) {
            soma += (cpf.charAt(indice) - '0') * (11 - indice);
        }
        resto = soma % 11;
        cpf.append(resto < 2 ? 0 : 11 - resto);
        return cpf.toString();
    }

    private String criarAdminComEmailVerificado() {
        String email = "admin-" + UUID.randomUUID() + "@example.invalid";
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO users (id, full_name, email_normalized) VALUES (?, ?, ?)",
                id, "Admin de Teste", email);
        jdbcTemplate.update("INSERT INTO user_credentials (user_id, password_hash) VALUES (?, ?)",
                id, passwordEncoder.encode("Barbearia!Segura2026"));
        jdbcTemplate.update("INSERT INTO user_contacts (id, user_id, contact_type, value_normalized, "
                        + "is_primary, verified_at) VALUES (?, ?, 'EMAIL', ?, TRUE, CURRENT_TIMESTAMP)",
                UUID.randomUUID(), id, email);
        jdbcTemplate.update("INSERT INTO user_roles (user_id, role_code) VALUES (?, 'ADMIN_GLOBAL')", id);
        return email;
    }

    private MvcResult entrar(String email, String senha) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").with(csrf()).with(this::definirIpDoTeste)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha)))
                .andExpect(status().isOk()).andReturn();
    }

    private org.springframework.mock.web.MockHttpServletRequest definirIpDoTeste(
            org.springframework.mock.web.MockHttpServletRequest request) {
        request.setRemoteAddr(ipDoTeste);
        return request;
    }

    private JsonNode ler(MvcResult resultado) throws Exception {
        return objectMapper.readTree(resultado.getResponse().getContentAsString());
    }

    private String gerarTotp(String segredoBase32) throws Exception {
        final String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        byte[] segredo = new byte[segredoBase32.length() * 5 / 8];
        int buffer = 0;
        int bits = 0;
        int indice = 0;
        for (char caractere : segredoBase32.toCharArray()) {
            buffer = (buffer << 5) | alphabet.indexOf(caractere);
            bits += 5;
            if (bits >= 8) {
                segredo[indice++] = (byte) ((buffer >> (bits - 8)) & 0xff);
                bits -= 8;
            }
        }
        long passo = Instant.now().getEpochSecond() / 30;
        byte[] contador = new byte[8];
        for (int posicao = 7; posicao >= 0; posicao--) {
            contador[posicao] = (byte) (passo & 0xff);
            passo >>>= 8;
        }
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(segredo, "HmacSHA1"));
        byte[] resumo = mac.doFinal(contador);
        int deslocamento = resumo[resumo.length - 1] & 0x0f;
        int numero = ((resumo[deslocamento] & 0x7f) << 24)
                | ((resumo[deslocamento + 1] & 0xff) << 16)
                | ((resumo[deslocamento + 2] & 0xff) << 8)
                | (resumo[deslocamento + 3] & 0xff);
        return String.format(java.util.Locale.ROOT, "%06d", numero % 1_000_000);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class EmailFalsoConfiguration {
        @Bean
        @Primary
        EmailFalso emailTransacionalFalso() {
            return new EmailFalso();
        }
    }

    static class EmailFalso implements EmailTransacional {
        private final ConcurrentMap<String, String> codigosMfa = new ConcurrentHashMap<>();
        private final ConcurrentMap<String, String> tokensRecuperacao = new ConcurrentHashMap<>();
        private final AtomicInteger alertasBloqueio = new AtomicInteger();
        private final AtomicInteger alertasAlteracaoSenha = new AtomicInteger();

        @Override
        public void enviarRecuperacaoSenha(String email, String token) {
            tokensRecuperacao.put(email, token);
        }

        @Override
        public void enviarConvite(String email, String token) {
            tokensRecuperacao.put("convite:" + email, token);
        }

        @Override
        public void enviarCodigoMfa(String email, String codigo) {
            codigosMfa.put(email, codigo);
        }

        @Override
        public void enviarCodigoVerificacao(String email, String codigo) {
            codigosMfa.put("verificacao:" + email, codigo);
        }

        @Override
        public void enviarAlertaBloqueio(String email) {
            alertasBloqueio.incrementAndGet();
        }

        @Override
        public void enviarAlertaNovoDispositivo(String email) {
            // O teste valida envio sem registrar dados pessoais.
        }

        @Override
        public void enviarAlertaAlteracaoSenha(String email) {
            alertasAlteracaoSenha.incrementAndGet();
        }

        String codigoMfa(String email) {
            return codigosMfa.get(email);
        }

        String tokenRecuperacao(String email) {
            return tokensRecuperacao.get(email);
        }

        String tokenConvite(String email) {
            return tokensRecuperacao.get("convite:" + email);
        }

        int alertasBloqueio() {
            return alertasBloqueio.get();
        }

        int alertasAlteracaoSenha() {
            return alertasAlteracaoSenha.get();
        }
    }
}
