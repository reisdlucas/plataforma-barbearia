package br.com.plataformabarbearias.autenticacao.service;

import br.com.plataformabarbearias.autenticacao.dto.CadastroClienteRequest;
import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository.Convite;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository.TokenRecuperacao;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class AutenticacaoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AutenticacaoService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioAutenticacaoRepository usuarioRepository;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final EmailTransacional emailTransacional;
    private final SessaoRepository sessaoRepository;
    private final ApplicationEventPublisher eventPublisher;

    public AutenticacaoService(UsuarioAutenticacaoRepository usuarioRepository,
            AuthenticationManager authenticationManager, PasswordEncoder passwordEncoder,
            EmailTransacional emailTransacional, SessaoRepository sessaoRepository,
            ApplicationEventPublisher eventPublisher) {
        this.usuarioRepository = usuarioRepository;
        this.authenticationManager = authenticationManager;
        this.passwordEncoder = passwordEncoder;
        this.emailTransacional = emailTransacional;
        this.sessaoRepository = sessaoRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ContaAutenticada cadastrarCliente(CadastroClienteRequest request) {
        String email = normalizarEmail(request.email());
        validarSenha(request.senha(), request.nome(), email, null);
        UUID id = UUID.randomUUID();
        try {
            usuarioRepository.criarContaCliente(id, request.nome().trim(), email,
                    passwordEncoder.encode(request.senha()), request.versaoTermos(), request.versaoPrivacidade());
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Não foi possível criar a conta com os dados informados");
        }
        return usuarioRepository.exigirPorEmail(email);
    }

    @Transactional
    public void criarAdministradorInicial(String nome, String emailInformado, String senha,
            String versaoTermos, String versaoPrivacidade) {
        if (usuarioRepository.administradorGlobalExiste()) {
            return;
        }
        String email = normalizarEmail(emailInformado);
        if (usuarioRepository.emailExiste(email)) {
            throw new IllegalStateException(
                    "O e-mail configurado para o administrador inicial já pertence a outra conta");
        }
        validarSenha(senha, nome, email, null);
        usuarioRepository.criarAdministradorInicial(UUID.randomUUID(), nome.trim(), email,
                passwordEncoder.encode(senha), versaoTermos, versaoPrivacidade);
    }

    @Transactional
    public ContaAutenticada alterarSenha(ContaAutenticada conta, String senhaAtual, String novaSenha) {
        if (!passwordEncoder.matches(senhaAtual, conta.senhaHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha atual inválida");
        }
        validarSenha(novaSenha, conta.nome(), conta.email(), conta.id());
        usuarioRepository.alterarSenha(conta.id(), passwordEncoder.encode(novaSenha));
        enviarAlertaAlteracaoSenha(conta);
        return usuarioRepository.exigirPorId(conta.id());
    }

    @Transactional
    public void solicitarRecuperacaoSenha(String emailInformado) {
        String email = normalizarEmail(emailInformado);
        usuarioRepository.buscarPorEmail(email).filter(conta -> usuarioRepository.emailVerificado(conta.id()))
                .ifPresent(conta -> {
            String token = gerarToken();
            UUID tokenId = usuarioRepository.criarTokenRecuperacao(conta.id(), hash(token));
            try {
                emailTransacional.enviarRecuperacaoSenha(email, token);
            } catch (MailException exception) {
                usuarioRepository.consumirTokenRecuperacao(tokenId);
                LOGGER.warn("Falha de entrega de e-mail de recuperação para a conta {}", conta.id());
            }
        });
    }

    @Transactional
    public void redefinirSenha(String token, String novaSenha) {
        TokenRecuperacao tokenRecuperacao = usuarioRepository.buscarTokenRecuperacao(hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Link de recuperação inválido ou expirado"));
        ContaAutenticada conta = usuarioRepository.exigirPorId(tokenRecuperacao.userId());
        validarSenha(novaSenha, conta.nome(), conta.email(), conta.id());
        if (!usuarioRepository.consumirTokenRecuperacao(tokenRecuperacao.id())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link de recuperação inválido ou expirado");
        }
        usuarioRepository.alterarSenha(conta.id(), passwordEncoder.encode(novaSenha));
        sessaoRepository.revogarTodas(conta.id());
        enviarAlertaAlteracaoSenha(conta);
    }

    @Transactional
    public Convite criarConvite(String emailInformado, String papel, UUID barbershopId, UUID convidadoPor) {
        String email = normalizarEmail(emailInformado);
        if (!List.of("ADMIN_GLOBAL", "GERENTE", "BARBEIRO").contains(papel)
                || ("ADMIN_GLOBAL".equals(papel) != (barbershopId == null))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Papel ou escopo do convite inválido");
        }
        String token = gerarToken();
        Convite convite = usuarioRepository.criarConvite(UUID.randomUUID(), email, papel,
                barbershopId, hash(token), convidadoPor);
        try {
            emailTransacional.enviarConvite(email, token);
        } catch (MailException exception) {
            LOGGER.warn("Falha de entrega do convite {}", convite.id());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Não foi possível entregar o convite");
        }
        return convite;
    }

    @Transactional
    public void aceitarConvite(String token, String nome, String senha,
            String versaoTermos, String versaoPrivacidade) {
        Convite convite = usuarioRepository.buscarConvite(hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Convite inválido, expirado ou já utilizado"));
        ContaAutenticada existente = usuarioRepository.buscarPorEmail(convite.email()).orElse(null);
        UUID userId;
        if (existente == null) {
            validarSenha(senha, nome, convite.email(), null);
            userId = UUID.randomUUID();
            usuarioRepository.criarContaConvidada(userId, nome.trim(), convite.email(),
                    passwordEncoder.encode(senha), convite.papel(), convite.convidadoPor(),
                    versaoTermos, versaoPrivacidade);
        } else {
            if (!existente.isEnabled() || !passwordEncoder.matches(senha, existente.senhaHash())) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Não foi possível validar as credenciais da conta existente");
            }
            if (!existente.papeis().contains(convite.papel())) {
                try {
                    usuarioRepository.adicionarPapel(existente.id(), convite.papel(), convite.convidadoPor());
                } catch (DuplicateKeyException exception) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "A conta já possui este papel");
                }
            }
            userId = existente.id();
        }
        if (!usuarioRepository.aceitarConvite(convite.id())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O convite já foi aceito ou expirou");
        }
        eventPublisher.publishEvent(new ConviteAceitoEvent(convite.id(), userId, convite.email(),
                convite.papel(), convite.barbershopId(), convite.convidadoPor(), nome.trim()));
    }

    public ContaAutenticada autenticar(String emailInformado, String senha) {
        String email = normalizarEmail(emailInformado);
        Authentication autenticacao;
        try {
            autenticacao = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, senha));
        } catch (LockedException exception) {
            throw new ResponseStatusException(HttpStatus.LOCKED, "Conta temporariamente bloqueada");
        } catch (BadCredentialsException | UsernameNotFoundException exception) {
            usuarioRepository.registrarFalhaDeLogin(email);
            if (usuarioRepository.buscarBloqueio(email).isPresent()) {
                usuarioRepository.buscarPorEmail(email)
                        .filter(conta -> usuarioRepository.emailVerificado(conta.id()))
                        .ifPresent(this::enviarAlertaBloqueio);
                throw new ResponseStatusException(HttpStatus.LOCKED, "Conta temporariamente bloqueada");
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos");
        }
        ContaAutenticada conta = (ContaAutenticada) autenticacao.getPrincipal();
        usuarioRepository.zerarFalhasDeLogin(conta.id());
        return conta;
    }

    private void enviarAlertaBloqueio(ContaAutenticada conta) {
        try {
            emailTransacional.enviarAlertaBloqueio(conta.email());
        } catch (MailException exception) {
            LOGGER.warn("Falha ao enviar alerta de bloqueio para a conta {}", conta.id());
        }
    }

    private void enviarAlertaAlteracaoSenha(ContaAutenticada conta) {
        if (!usuarioRepository.emailVerificado(conta.id())) {
            return;
        }
        try {
            emailTransacional.enviarAlertaAlteracaoSenha(conta.email());
        } catch (MailException exception) {
            LOGGER.warn("Falha ao enviar alerta de alteração de senha para a conta {}", conta.id());
        }
    }

    private void validarSenha(String senha, String nome, String email, UUID userId) {
        UsuarioAutenticacaoRepository.PoliticaSenha politica = usuarioRepository.buscarPoliticaSenha();
        if (senha.length() < politica.tamanhoMinimo()
                || politica.exigeMaiuscula() && !senha.matches(".*[A-Z].*")
                || politica.exigeMinuscula() && !senha.matches(".*[a-z].*")
                || politica.exigeNumero() && !senha.matches(".*[0-9].*")
                || politica.exigeEspecial() && !senha.matches(".*[^A-Za-z0-9].*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A senha deve atender à política de tamanho e complexidade vigente");
        }
        if (senha.equalsIgnoreCase(email) || senha.equalsIgnoreCase(nome.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A senha não pode ser igual ao nome ou e-mail");
        }
        if (userId != null && usuarioRepository.senhaUsadaRecentemente(userId, senha, passwordEncoder)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A senha não pode reutilizar uma das últimas cinco");
        }
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String gerarToken() {
        byte[] token = new byte[32];
        RANDOM.nextBytes(token);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }

    private String hash(String valor) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível", exception);
        }
    }
}
