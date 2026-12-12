package br.com.plataformabarbearias.autenticacao.service;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class SessaoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessaoService.class);

    private final SessaoRepository sessaoRepository;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfAuthenticationStrategy csrfAuthenticationStrategy;
    private final EmailTransacional emailTransacional;
    private final UsuarioAutenticacaoRepository usuarioRepository;

    public SessaoService(SessaoRepository sessaoRepository,
            SecurityContextRepository securityContextRepository,
            CsrfAuthenticationStrategy csrfAuthenticationStrategy,
            EmailTransacional emailTransacional,
            UsuarioAutenticacaoRepository usuarioRepository) {
        this.sessaoRepository = sessaoRepository;
        this.securityContextRepository = securityContextRepository;
        this.csrfAuthenticationStrategy = csrfAuthenticationStrategy;
        this.emailTransacional = emailTransacional;
        this.usuarioRepository = usuarioRepository;
    }

    public void estabelecer(ContaAutenticada conta, org.springframework.security.core.Authentication autenticacao,
            HttpServletRequest request, HttpServletResponse response) {
        String userAgent = request.getHeader("User-Agent");
        boolean dispositivoNovo = !sessaoRepository.dispositivoConhecido(conta.id(), userAgent);
        csrfAuthenticationStrategy.onAuthentication(autenticacao, request, response);
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setMaxInactiveInterval(-1);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        sessaoRepository.registrar(conta.id(), session.getId(), request.getHeader("X-Device-Name"),
                userAgent, request.getRemoteAddr());
        if (dispositivoNovo && usuarioRepository.emailVerificado(conta.id())) {
            try {
                emailTransacional.enviarAlertaNovoDispositivo(conta.email());
            } catch (MailException exception) {
                LOGGER.warn("Falha ao enviar alerta de novo dispositivo para a conta {}", conta.id());
            }
        }
    }

    public void atualizarPrincipal(ContaAutenticada conta, HttpServletRequest request, HttpServletResponse response) {
        org.springframework.security.authentication.UsernamePasswordAuthenticationToken autenticacao =
                org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
                        conta, null, conta.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    public void revogarAtual(ContaAutenticada conta, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            sessaoRepository.revogarAtual(conta.id(), session.getId());
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    public String hashSessaoAtual(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : SessaoRepository.hashIdSessao(session.getId());
    }
}
