package br.com.plataformabarbearias.autenticacao.service;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;

@ExtendWith(MockitoExtension.class)
class SessaoServiceTest {

    @Mock private SessaoRepository sessaoRepository;
    @Mock private SecurityContextRepository securityContextRepository;
    @Mock private CsrfAuthenticationStrategy csrfAuthenticationStrategy;
    @Mock private EmailTransacional emailTransacional;
    @Mock private UsuarioAutenticacaoRepository usuarioRepository;

    private SessaoService service;
    private ContaAutenticada conta;

    @BeforeEach
    void configurar() {
        service = new SessaoService(sessaoRepository, securityContextRepository, csrfAuthenticationStrategy,
                emailTransacional, usuarioRepository);
        conta = new ContaAutenticada(UUID.randomUUID(), "Cliente QA", "qa@example.invalid", "hash", "ACTIVE", null,
                List.of("CLIENTE"), false);
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void estabelecerRotacionaIdPersisteContextoSemExpiracaoERegistraDispositivo() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("User-Agent", "QA Browser");
        request.addHeader("X-Device-Name", "Navegador de teste");
        request.setRemoteAddr("192.0.2.10");
        MockHttpServletResponse response = new MockHttpServletResponse();
        var autenticacao = UsernamePasswordAuthenticationToken.authenticated(conta, null, conta.getAuthorities());
        when(sessaoRepository.dispositivoConhecido(conta.id(), "QA Browser")).thenReturn(false);
        when(usuarioRepository.emailVerificado(conta.id())).thenReturn(true);

        service.estabelecer(conta, autenticacao, request, response);

        MockHttpSession session = (MockHttpSession) request.getSession(false);
        org.assertj.core.api.Assertions.assertThat(session).isNotNull();
        org.assertj.core.api.Assertions.assertThat(session.getMaxInactiveInterval()).isEqualTo(-1);
        verify(csrfAuthenticationStrategy).onAuthentication(autenticacao, request, response);
        verify(securityContextRepository).saveContext(SecurityContextHolder.getContext(), request, response);
        verify(sessaoRepository).registrar(conta.id(), session.getId(), "Navegador de teste", "QA Browser",
                "192.0.2.10");
        verify(emailTransacional).enviarAlertaNovoDispositivo(conta.email());
    }

    @Test
    void naoEnviaAlertaParaDispositivoConhecidoOuEmailNaoVerificado() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("User-Agent", "QA Browser");
        var autenticacao = UsernamePasswordAuthenticationToken.authenticated(conta, null, conta.getAuthorities());
        when(sessaoRepository.dispositivoConhecido(conta.id(), "QA Browser")).thenReturn(true);

        service.estabelecer(conta, autenticacao, request, new MockHttpServletResponse());

        verify(usuarioRepository, never()).emailVerificado(conta.id());
        verify(emailTransacional, never()).enviarAlertaNovoDispositivo(anyString());
    }

    @Test
    void revogacaoDaSessaoAtualInvalidaCookieEContexto() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        request.setSession(session);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(conta, null, conta.getAuthorities()));

        service.revogarAtual(conta, request);

        verify(sessaoRepository).revogarAtual(conta.id(), session.getId());
        org.assertj.core.api.Assertions.assertThat(session.isInvalid()).isTrue();
        org.assertj.core.api.Assertions.assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void hashAtualNaoCriaSessaoInexistente() {
        org.assertj.core.api.Assertions.assertThat(service.hashSessaoAtual(new MockHttpServletRequest())).isNull();
    }
}
