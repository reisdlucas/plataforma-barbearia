package br.com.plataformabarbearias.autenticacao.controller;

import br.com.plataformabarbearias.autenticacao.dto.CadastroClienteRequest;
import br.com.plataformabarbearias.autenticacao.dto.AlteracaoSenhaRequest;
import br.com.plataformabarbearias.autenticacao.dto.ContaResponse;
import br.com.plataformabarbearias.autenticacao.dto.LoginRequest;
import br.com.plataformabarbearias.autenticacao.dto.LoginResponse;
import br.com.plataformabarbearias.autenticacao.dto.DesafioMfaRequest;
import br.com.plataformabarbearias.autenticacao.dto.CadastroTotpRequest;
import br.com.plataformabarbearias.autenticacao.dto.SolicitacaoRecuperacaoRequest;
import br.com.plataformabarbearias.autenticacao.dto.RedefinicaoSenhaRequest;
import br.com.plataformabarbearias.autenticacao.dto.CriarConviteRequest;
import br.com.plataformabarbearias.autenticacao.dto.AceitarConviteRequest;
import br.com.plataformabarbearias.autenticacao.dto.ConviteResponse;
import br.com.plataformabarbearias.autenticacao.dto.SessaoResponse;
import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository;
import br.com.plataformabarbearias.autenticacao.service.AutenticacaoService;
import br.com.plataformabarbearias.autenticacao.service.SessaoService;
import br.com.plataformabarbearias.autenticacao.service.MfaService;
import br.com.plataformabarbearias.autenticacao.service.MfaService.ResultadoLogin;
import br.com.plataformabarbearias.autenticacao.service.LimitadorRequisicoesAutenticacao;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AutenticacaoController {

    private final AutenticacaoService autenticacaoService;
    private final SessaoService sessaoService;
    private final SessaoRepository sessaoRepository;
    private final MfaService mfaService;
    private final LimitadorRequisicoesAutenticacao limitador;

    public AutenticacaoController(AutenticacaoService autenticacaoService, SessaoService sessaoService,
            SessaoRepository sessaoRepository, MfaService mfaService,
            LimitadorRequisicoesAutenticacao limitador) {
        this.autenticacaoService = autenticacaoService;
        this.sessaoService = sessaoService;
        this.sessaoRepository = sessaoRepository;
        this.mfaService = mfaService;
        this.limitador = limitador;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/register")
    public ResponseEntity<ContaResponse> cadastrar(@Valid @RequestBody CadastroClienteRequest request) {
        ContaAutenticada conta = autenticacaoService.cadastrarCliente(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ContaResponse.de(conta));
    }

    @PostMapping("/login")
    public LoginResponse entrar(@Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest, HttpServletResponse response) {
        limitador.exigirPermissao("login", servletRequest.getRemoteAddr(), 10, Duration.ofMinutes(1));
        ContaAutenticada conta = autenticacaoService.autenticar(request.email(), request.senha());
        ResultadoLogin resultado = mfaService.iniciarLogin(conta);
        if (resultado.mfaNecessario()) {
            return LoginResponse.de(resultado);
        }
        estabelecerSessao(conta, servletRequest, response);
        return LoginResponse.de(resultado);
    }

    @PostMapping("/mfa/verify")
    public LoginResponse verificarMfa(@Valid @RequestBody DesafioMfaRequest request,
            HttpServletRequest servletRequest, HttpServletResponse response) {
        ResultadoLogin resultado = mfaService.verificar(request.tokenDesafio(),
                request.codigo(), request.codigoRecuperacao(), request.metodo());
        estabelecerSessao(resultado.conta(), servletRequest, response);
        return LoginResponse.de(resultado);
    }

    @PostMapping("/mfa/totp/enroll")
    public MfaService.InicioTotp iniciarCadastroTotp(@Valid @RequestBody DesafioMfaRequest request) {
        return mfaService.iniciarCadastroTotp(request.tokenDesafio());
    }

    @PostMapping("/mfa/email/enroll")
    public ResponseEntity<MensagemResponse> iniciarCadastroEmail(@Valid @RequestBody DesafioMfaRequest request) {
        mfaService.iniciarCadastroEmail(request.tokenDesafio());
        return ResponseEntity.accepted().body(new MensagemResponse("Código de confirmação enviado."));
    }

    @PostMapping("/mfa/email/confirm")
    public LoginResponse confirmarCadastroEmail(@Valid @RequestBody CadastroTotpRequest request,
            HttpServletRequest servletRequest, HttpServletResponse response) {
        ResultadoLogin resultado = mfaService.confirmarCadastroEmail(request.tokenDesafio(), request.codigo());
        estabelecerSessao(resultado.conta(), servletRequest, response);
        return LoginResponse.de(resultado);
    }

    @PostMapping("/mfa/email/send")
    public ResponseEntity<MensagemResponse> enviarCodigoMfaEmail(@Valid @RequestBody DesafioMfaRequest request,
            HttpServletRequest servletRequest) {
        limitador.exigirPermissao("mfa-email", servletRequest.getRemoteAddr(), 3, Duration.ofMinutes(5));
        mfaService.enviarCodigoParaDesafio(request.tokenDesafio());
        return ResponseEntity.accepted().body(new MensagemResponse("Código de autenticação enviado."));
    }

    @PostMapping("/mfa/enrollment-challenge")
    public DesafioMfaResponse iniciarConfiguracaoMfa(@AuthenticationPrincipal ContaAutenticada conta) {
        return new DesafioMfaResponse(mfaService.iniciarConfiguracaoOpcional(conta));
    }

    @PostMapping("/email-verification/request")
    public ResponseEntity<MensagemResponse> solicitarVerificacaoEmail(
            @AuthenticationPrincipal ContaAutenticada conta, HttpServletRequest servletRequest) {
        limitador.exigirPermissao("verificacao-email", servletRequest.getRemoteAddr(), 3, Duration.ofMinutes(15));
        mfaService.solicitarVerificacaoEmail(conta);
        return ResponseEntity.accepted().body(
                new MensagemResponse("Se necessário, enviaremos um código de confirmação."));
    }

    @PostMapping("/email-verification/confirm")
    public ResponseEntity<Void> confirmarVerificacaoEmail(@AuthenticationPrincipal ContaAutenticada conta,
            @Valid @RequestBody ConfirmarCodigoRequest request) {
        mfaService.confirmarVerificacaoEmail(conta, request.codigo());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mfa/totp/confirm")
    public LoginResponse confirmarCadastroTotp(@Valid @RequestBody CadastroTotpRequest request,
            HttpServletRequest servletRequest, HttpServletResponse response) {
        ResultadoLogin resultado = mfaService.confirmarCadastroTotp(request.tokenDesafio(), request.codigo());
        estabelecerSessao(resultado.conta(), servletRequest, response);
        return LoginResponse.de(resultado);
    }

    private void estabelecerSessao(ContaAutenticada conta, HttpServletRequest request, HttpServletResponse response) {
        UsernamePasswordAuthenticationToken autenticacao = UsernamePasswordAuthenticationToken.authenticated(
                conta, null, conta.getAuthorities());
        sessaoService.estabelecer(conta, autenticacao, request, response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> sair(@AuthenticationPrincipal ContaAutenticada conta,
            HttpServletRequest request) {
        sessaoService.revogarAtual(conta, request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ContaResponse contaAtual(@AuthenticationPrincipal ContaAutenticada conta) {
        return ContaResponse.de(conta);
    }

    @PostMapping("/password/change")
    public ResponseEntity<Void> alterarSenha(@AuthenticationPrincipal ContaAutenticada conta,
            @Valid @RequestBody AlteracaoSenhaRequest request,
            HttpServletRequest servletRequest, HttpServletResponse response) {
        ContaAutenticada contaAtualizada = autenticacaoService.alterarSenha(
                conta, request.senhaAtual(), request.novaSenha());
        sessaoService.atualizarPrincipal(contaAtualizada, servletRequest, response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password/recovery")
    public ResponseEntity<MensagemResponse> solicitarRecuperacao(
            @Valid @RequestBody SolicitacaoRecuperacaoRequest request, HttpServletRequest servletRequest) {
        limitador.exigirPermissao("recuperacao", servletRequest.getRemoteAddr(), 5, Duration.ofMinutes(15));
        autenticacaoService.solicitarRecuperacaoSenha(request.email());
        return ResponseEntity.accepted().body(new MensagemResponse(
                "Se houver uma conta para este e-mail, enviaremos instruções de recuperação."));
    }

    @PostMapping("/password/reset")
    public ResponseEntity<Void> redefinirSenha(@Valid @RequestBody RedefinicaoSenhaRequest request,
            HttpServletRequest servletRequest) {
        limitador.exigirPermissao("redefinicao", servletRequest.getRemoteAddr(), 5, Duration.ofMinutes(15));
        autenticacaoService.redefinirSenha(request.token(), request.novaSenha());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/invitations")
    @PreAuthorize("hasRole('ADMIN_GLOBAL')")
    public ResponseEntity<ConviteResponse> criarConvite(@Valid @RequestBody CriarConviteRequest request,
            @AuthenticationPrincipal ContaAutenticada conta, HttpServletRequest servletRequest) {
        if (!"ADMIN_GLOBAL".equals(request.papel())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Convites de equipe devem ser criados no contexto da barbearia");
        }
        limitador.exigirPermissao("convite", servletRequest.getRemoteAddr(), 10, Duration.ofHours(1));
        var convite = autenticacaoService.criarConvite(request.email(), request.papel(),
                request.barbershopId(), conta.id());
        return ResponseEntity.status(HttpStatus.CREATED).body(ConviteResponse.de(convite));
    }

    @PostMapping("/invitations/accept")
    public ResponseEntity<Void> aceitarConvite(@Valid @RequestBody AceitarConviteRequest request,
            HttpServletRequest servletRequest) {
        limitador.exigirPermissao("aceite-convite", servletRequest.getRemoteAddr(), 10, Duration.ofMinutes(15));
        autenticacaoService.aceitarConvite(request.token(), request.nome(), request.senha(),
                request.versaoTermos(), request.versaoPrivacidade());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sessions")
    public List<SessaoResponse> listarSessoes(@AuthenticationPrincipal ContaAutenticada conta,
            HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return sessaoRepository.listar(conta.id()).stream()
                .map(item -> SessaoResponse.de(item, session != null
                        && sessaoRepository.ehSessaoAtual(conta.id(), item.id(), session.getId())))
                .toList();
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Void> revogarSessao(@AuthenticationPrincipal ContaAutenticada conta,
            @PathVariable UUID id, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null && sessaoRepository.ehSessaoAtual(conta.id(), id, session.getId())) {
            sessaoRepository.revogar(conta.id(), id);
            session.invalidate();
            return ResponseEntity.noContent().build();
        }
        return sessaoRepository.revogar(conta.id(), id)
                ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/sessions/others")
    public ResponseEntity<Void> revogarOutrasSessoes(@AuthenticationPrincipal ContaAutenticada conta,
            HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            sessaoRepository.revogarOutras(conta.id(), session.getId());
        }
        return ResponseEntity.noContent().build();
    }

    public record CsrfResponse(String headerName, String token) {
    }

    public record MensagemResponse(String mensagem) {
    }

    public record ConfirmarCodigoRequest(@jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Size(min = 6, max = 6) String codigo) {
    }

    public record DesafioMfaResponse(String tokenDesafio) {
    }
}
