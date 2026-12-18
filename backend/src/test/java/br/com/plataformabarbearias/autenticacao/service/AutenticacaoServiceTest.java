package br.com.plataformabarbearias.autenticacao.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.plataformabarbearias.autenticacao.dto.CadastroClienteRequest;
import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.MailSendException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AutenticacaoServiceTest {

    @Mock private UsuarioAutenticacaoRepository usuarioRepository;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailTransacional emailTransacional;
    @Mock private SessaoRepository sessaoRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    private AutenticacaoService service;

    @BeforeEach
    void configurar() {
        service = new AutenticacaoService(usuarioRepository, authenticationManager, passwordEncoder,
                emailTransacional, sessaoRepository, eventPublisher);
    }

    @Test
    void cadastroNormalizaEmailEArmazenaSomenteHash() {
        CadastroClienteRequest request = new CadastroClienteRequest("  Cliente QA  ", "  QA@EXAMPLE.INVALID ",
                "SenhaForte123!", "termos-v1", "privacidade-v1");
        ContaAutenticada conta = conta("qa@example.invalid");
        politicaSenhaValida();
        when(passwordEncoder.encode(request.senha())).thenReturn("hash-seguro");
        when(usuarioRepository.exigirPorEmail("qa@example.invalid")).thenReturn(conta);

        assertThat(service.cadastrarCliente(request)).isSameAs(conta);

        verify(usuarioRepository).criarContaCliente(any(UUID.class), eq("Cliente QA"), eq("qa@example.invalid"),
                eq("hash-seguro"), eq("termos-v1"), eq("privacidade-v1"));
        verify(usuarioRepository, never()).criarContaCliente(any(UUID.class), anyString(), eq("QA@EXAMPLE.INVALID"),
                anyString(), anyString(), anyString());
    }

    @Test
    void cadastroRejeitaSenhaQueNaoAtendePoliticaAntesDePersistir() {
        CadastroClienteRequest request = new CadastroClienteRequest("Cliente", "cliente@example.invalid",
                "curta", "v1", "v1");
        politicaSenhaValida();

        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() -> service.cadastrarCliente(request))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(usuarioRepository, never()).criarContaCliente(any(), anyString(), anyString(), anyString(),
                anyString(), anyString());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void cadastroConverteColisaoUnicaEmConflitoSemVazarDetalhes() {
        CadastroClienteRequest request = new CadastroClienteRequest("Cliente", "cliente@example.invalid",
                "SenhaForte123!", "v1", "v1");
        politicaSenhaValida();
        when(passwordEncoder.encode(request.senha())).thenReturn("hash");
        doThrow(new DuplicateKeyException("email duplicado com dado interno"))
                .when(usuarioRepository).criarContaCliente(any(), anyString(), anyString(), anyString(),
                        anyString(), anyString());

        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() -> service.cadastrarCliente(request))
                .satisfies(erro -> {
                    assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(erro.getReason()).doesNotContain("dado interno");
                });
        verify(usuarioRepository, never()).exigirPorEmail(anyString());
    }

    @Test
    void autenticacaoNormalizaEmailEZeraContadorAposSucesso() {
        ContaAutenticada conta = conta("qa@example.invalid");
        Authentication autenticacao = org.mockito.Mockito.mock(Authentication.class);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(autenticacao);
        when(autenticacao.getPrincipal()).thenReturn(conta);

        assertThat(service.autenticar(" QA@EXAMPLE.INVALID ", "SenhaForte123!")).isSameAs(conta);

        ArgumentCaptor<UsernamePasswordAuthenticationToken> captor =
                ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);
        verify(authenticationManager).authenticate(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("qa@example.invalid");
        verify(usuarioRepository).zerarFalhasDeLogin(conta.id());
    }

    @Test
    void credenciaisInvalidasIncrementamFalhasSemExporExistenciaDaConta() {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("inválida"));
        when(usuarioRepository.buscarBloqueio("ausente@example.invalid")).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.autenticar("ausente@example.invalid", "incorreta"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));

        verify(usuarioRepository).registrarFalhaDeLogin("ausente@example.invalid");
        verify(usuarioRepository, never()).zerarFalhasDeLogin(any());
    }

    @Test
    void contaBloqueadaNaoIncrementaNovamenteAsFalhas() {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new LockedException("bloqueada"));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.autenticar("qa@example.invalid", "senha"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.LOCKED));

        verify(usuarioRepository, never()).registrarFalhaDeLogin(anyString());
    }

    @Test
    void recuperarSenhaSoEnviaTokenParaEmailVerificadoEArmazenaHash() {
        ContaAutenticada conta = conta("qa@example.invalid");
        when(usuarioRepository.buscarPorEmail("qa@example.invalid")).thenReturn(Optional.of(conta));
        when(usuarioRepository.emailVerificado(conta.id())).thenReturn(true);
        when(usuarioRepository.criarTokenRecuperacao(eq(conta.id()), anyString())).thenReturn(UUID.randomUUID());

        service.solicitarRecuperacaoSenha(" QA@EXAMPLE.INVALID ");

        ArgumentCaptor<String> tokenCapturado = ArgumentCaptor.forClass(String.class);
        verify(emailTransacional).enviarRecuperacaoSenha(eq(conta.email()), tokenCapturado.capture());
        ArgumentCaptor<String> hashCapturado = ArgumentCaptor.forClass(String.class);
        verify(usuarioRepository).criarTokenRecuperacao(eq(conta.id()), hashCapturado.capture());
        assertThat(tokenCapturado.getValue()).isNotBlank();
        assertThat(hashCapturado.getValue()).hasSize(64).isNotEqualTo(tokenCapturado.getValue());
    }

    @Test
    void recuperacaoNaoRevelaContaInexistenteOuEmailNaoVerificado() {
        service.solicitarRecuperacaoSenha("ausente@example.invalid");
        when(usuarioRepository.buscarPorEmail("nao-verificado@example.invalid")).thenReturn(Optional.of(
                new ContaAutenticada(UUID.randomUUID(), "QA", "nao-verificado@example.invalid", "hash", "ACTIVE",
                        null, List.of("CLIENTE"), false)));
        when(usuarioRepository.emailVerificado(any())).thenReturn(false);
        service.solicitarRecuperacaoSenha("nao-verificado@example.invalid");

        verify(emailTransacional, never()).enviarRecuperacaoSenha(anyString(), anyString());
        verify(usuarioRepository, never()).criarTokenRecuperacao(any(), anyString());
    }

    @Test
    void bootstrapDeAdministradorEIdempotenteQuandoJaExisteAdministradorGlobal() {
        when(usuarioRepository.administradorGlobalExiste()).thenReturn(true);

        service.criarAdministradorInicial("Admin QA", "qa@example.invalid", "senha", "t1", "p1");

        verify(usuarioRepository, never()).emailExiste(anyString());
        verify(usuarioRepository, never()).criarAdministradorInicial(any(), anyString(), anyString(), anyString(),
                anyString(), anyString());
    }

    @Test
    void bootstrapRecusaEmailJaAssociadoAOutraConta() {
        when(usuarioRepository.administradorGlobalExiste()).thenReturn(false);
        when(usuarioRepository.emailExiste("qa@example.invalid")).thenReturn(true);

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> service.criarAdministradorInicial("Admin QA", " QA@EXAMPLE.INVALID ",
                        "SenhaForte123!", "t1", "p1"));

        verify(usuarioRepository, never()).criarAdministradorInicial(any(), anyString(), anyString(), anyString(),
                anyString(), anyString());
    }

    @Test
    void alteracaoDeSenhaValidaAtualizaHashERecuperaConta() {
        ContaAutenticada conta = conta("qa@example.invalid");
        politicaSenhaValida();
        when(passwordEncoder.matches("senha atual", conta.senhaHash())).thenReturn(true);
        when(usuarioRepository.senhaUsadaRecentemente(conta.id(), "NovaSenha123!", passwordEncoder))
                .thenReturn(false);
        when(passwordEncoder.encode("NovaSenha123!")).thenReturn("novo-hash");
        when(usuarioRepository.emailVerificado(conta.id())).thenReturn(false);
        when(usuarioRepository.exigirPorId(conta.id())).thenReturn(conta);

        assertThat(service.alterarSenha(conta, "senha atual", "NovaSenha123!")).isSameAs(conta);

        verify(usuarioRepository).alterarSenha(conta.id(), "novo-hash");
        verify(emailTransacional, never()).enviarAlertaAlteracaoSenha(anyString());
    }

    @Test
    void alteracaoDeSenhaBloqueiaReutilizacaoRecente() {
        ContaAutenticada conta = conta("qa@example.invalid");
        politicaSenhaValida();
        when(passwordEncoder.matches("senha atual", conta.senhaHash())).thenReturn(true);
        when(usuarioRepository.senhaUsadaRecentemente(conta.id(), "NovaSenha123!", passwordEncoder))
                .thenReturn(true);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.alterarSenha(conta, "senha atual", "NovaSenha123!"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(usuarioRepository, never()).alterarSenha(eq(conta.id()), anyString());
    }

    @Test
    void resetDeSenhaInvalidoERejeitadoSemAlterarCredencial() {
        when(usuarioRepository.buscarTokenRecuperacao(anyString())).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.redefinirSenha("token-invalido", "NovaSenha123!"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(usuarioRepository, never()).alterarSenha(any(), anyString());
    }

    @Test
    void conviteRecusaEscopoIncompativelAntesDeCriarRegistro() {
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.criarConvite("qa@example.invalid", "GERENTE", null, UUID.randomUUID()))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(usuarioRepository, never()).criarConvite(any(), anyString(), anyString(), any(), anyString(), any());
    }

    @Test
    void falhaNaEntregaDeConviteRetornaIndisponibilidadeSemTokenNoErro() {
        UUID barbershopId = UUID.randomUUID();
        when(usuarioRepository.criarConvite(any(), anyString(), eq("GERENTE"), eq(barbershopId),
                anyString(), any())).thenReturn(new UsuarioAutenticacaoRepository.Convite(UUID.randomUUID(),
                "gerente@example.invalid", "GERENTE", barbershopId, java.time.Instant.now().plusSeconds(3600),
                UUID.randomUUID()));
        doThrow(new MailSendException("transport details"))
                .when(emailTransacional).enviarConvite(eq("gerente@example.invalid"), anyString());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.criarConvite("gerente@example.invalid", "GERENTE", barbershopId,
                        UUID.randomUUID()))
                .satisfies(erro -> {
                    assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(erro.getReason()).doesNotContain("transport details");
                });
    }

    @Test
    void aceitarConviteAdicionaPapelAContaExistenteComCredencialValida() {
        UUID inviteId = UUID.randomUUID();
        ContaAutenticada existente = conta("gerente@example.invalid");
        UsuarioAutenticacaoRepository.Convite convite = new UsuarioAutenticacaoRepository.Convite(inviteId,
                existente.email(), "GERENTE", UUID.randomUUID(), java.time.Instant.now().plusSeconds(3600),
                UUID.randomUUID());
        when(usuarioRepository.buscarConvite(anyString())).thenReturn(Optional.of(convite));
        when(usuarioRepository.buscarPorEmail(existente.email())).thenReturn(Optional.of(existente));
        when(passwordEncoder.matches("SenhaForte123!", existente.senhaHash())).thenReturn(true);
        when(usuarioRepository.aceitarConvite(inviteId)).thenReturn(true);

        service.aceitarConvite("token-convite", "Gerente QA", "SenhaForte123!", "t1", "p1");

        verify(usuarioRepository).adicionarPapel(existente.id(), "GERENTE", convite.convidadoPor());
        verify(usuarioRepository).aceitarConvite(inviteId);
        verify(usuarioRepository, never()).criarContaConvidada(any(), anyString(), anyString(), anyString(),
                anyString(), any(), anyString(), anyString());
    }

    private ContaAutenticada conta(String email) {
        return new ContaAutenticada(UUID.randomUUID(), "Cliente QA", email, "hash", "ACTIVE", null,
                List.of("CLIENTE"), false);
    }

    private void politicaSenhaValida() {
        when(usuarioRepository.buscarPoliticaSenha())
                .thenReturn(new UsuarioAutenticacaoRepository.PoliticaSenha(12, true, true, true, true, 90));
    }
}
