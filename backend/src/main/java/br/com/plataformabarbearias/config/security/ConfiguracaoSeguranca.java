package br.com.plataformabarbearias.config.security;

import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository;
import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class ConfiguracaoSeguranca {

    @Bean
    UserDetailsService userDetailsService(UsuarioAutenticacaoRepository repository) {
        return email -> repository.buscarPorEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
                .map(conta -> (org.springframework.security.core.userdetails.UserDetails) conta)
                .orElseThrow(() -> new org.springframework.security.core.userdetails.UsernameNotFoundException(
                        "Credenciais inválidas"));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        HttpSessionCsrfTokenRepository repository = new HttpSessionCsrfTokenRepository();
        repository.setHeaderName("X-CSRF-TOKEN");
        return repository;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${CORS_ALLOWED_ORIGINS:}") String origins) {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> permitidas = Arrays.stream(origins.split(","))
                .map(String::trim).filter(origem -> !origem.isBlank()).toList();
        configuration.setAllowedOrigins(permitidas);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Content-Type", "X-CSRF-TOKEN"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfAuthenticationStrategy csrfAuthenticationStrategy(CsrfTokenRepository repository) {
        return new CsrfAuthenticationStrategy(repository);
    }

    @Bean
    FilterRegistrationBean<ValidacaoSessaoFilter> disableServletFilterRegistration(ValidacaoSessaoFilter filter) {
        FilterRegistrationBean<ValidacaoSessaoFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository,
            ValidacaoSessaoFilter validacaoSessaoFilter) throws Exception {
        http
                .cors(cors -> { })
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/public/**").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/register", "/api/v1/auth/login",
                                "/api/v1/auth/password/recovery", "/api/v1/auth/password/reset",
                                "/api/v1/auth/invitations/accept", "/api/v1/auth/mfa/verify",
                                "/api/v1/auth/mfa/totp/enroll", "/api/v1/auth/mfa/totp/confirm",
                                "/api/v1/auth/mfa/email/enroll", "/api/v1/auth/mfa/email/confirm",
                                "/api/v1/auth/mfa/email/send").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().access((authentication, context) -> {
                            org.springframework.security.core.Authentication atual = authentication.get();
                            if (atual == null || !atual.isAuthenticated()
                                    || atual instanceof AnonymousAuthenticationToken) {
                                return new AuthorizationDecision(false);
                            }
                            if (atual.getPrincipal() instanceof ContaAutenticada conta && conta.senhaExpirada()) {
                                String caminho = context.getRequest().getRequestURI();
                                boolean permitido = caminho.equals("/api/v1/auth/me")
                                        || caminho.equals("/api/v1/auth/password/change")
                                        || caminho.equals("/api/v1/auth/logout");
                                return new AuthorizationDecision(permitido);
                            }
                            return new AuthorizationDecision(true);
                        }))
                .addFilterAfter(validacaoSessaoFilter, SecurityContextHolderFilter.class)
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                    response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Não autenticado\","
                            + "\"status\":401,\"detail\":\"Autenticação necessária\"}");
                }).accessDeniedHandler((request, response, exception) -> {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                    response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Acesso negado\","
                            + "\"status\":403,\"detail\":\"Você não tem permissão para esta operação\"}");
                }))
                .formLogin(form -> form.disable());
        return http.build();
    }
}
