package br.com.plataformabarbearias.config.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository;
import jakarta.servlet.FilterChain;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class ValidacaoSessaoFilterTest {

    @Mock private SessaoRepository sessaoRepository;
    @Mock private FilterChain filterChain;

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void requisicaoAnonimaSegueSemValidacaoDeSessao() throws Exception {
        ValidacaoSessaoFilter filter = new ValidacaoSessaoFilter(sessaoRepository);

        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), filterChain);

        verify(filterChain).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verify(sessaoRepository, never()).validarEAtualizar(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void sessaoValidaAtualizaAtividadeEContinuaFluxo() throws Exception {
        ContaAutenticada conta = conta();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.setSession(session);
        autenticar(conta);
        when(sessaoRepository.validarEAtualizar(conta.id(), session.getId())).thenReturn(true);

        new ValidacaoSessaoFilter(sessaoRepository).doFilter(request, response, filterChain);

        verify(sessaoRepository).validarEAtualizar(conta.id(), session.getId());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void sessaoAusenteOuRevogadaLimpaContextoERetorna401SemExecutarProximoFiltro() throws Exception {
        ContaAutenticada conta = conta();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        request.setSession(session);
        autenticar(conta);
        when(sessaoRepository.validarEAtualizar(conta.id(), session.getId())).thenReturn(false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        new ValidacaoSessaoFilter(sessaoRepository).doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain, never()).doFilter(request, response);
    }

    private void autenticar(ContaAutenticada conta) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                conta, null, conta.getAuthorities()));
    }

    private ContaAutenticada conta() {
        return new ContaAutenticada(UUID.randomUUID(), "QA", "qa@example.invalid", "hash", "ACTIVE", null,
                List.of("CLIENTE"), false);
    }
}
