package br.com.plataformabarbearias.config.security;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ValidacaoSessaoFilter extends OncePerRequestFilter {

    private final SessaoRepository sessaoRepository;

    public ValidacaoSessaoFilter(SessaoRepository sessaoRepository) {
        this.sessaoRepository = sessaoRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof ContaAutenticada conta) {
            jakarta.servlet.http.HttpSession session = request.getSession(false);
            if (session == null || !sessaoRepository.validarEAtualizar(conta.id(), session.getId())) {
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
