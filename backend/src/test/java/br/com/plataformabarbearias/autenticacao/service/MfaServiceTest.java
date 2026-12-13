package br.com.plataformabarbearias.autenticacao.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.MfaRepository;
import br.com.plataformabarbearias.autenticacao.repository.MfaRepository.DesafioMfa;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class MfaServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final String TOKEN = "desafio-unitario";
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Mock private MfaRepository mfaRepository;
    @Mock private UsuarioAutenticacaoRepository usuarioRepository;
    @Mock private EmailTransacional emailTransacional;

    private ContaAutenticada cliente;
    private MfaService service;

    @BeforeEach
    void configurar() {
        cliente = new ContaAutenticada(USER_ID, "Cliente QA", "qa@example.invalid", "hash", "ACTIVE", null,
                List.of("CLIENTE"), false);
        service = new MfaService(mfaRepository, usuarioRepository, emailTransacional, KEY);
    }

    @Test
    void loginSemMfaParaClienteNaoExigeDesafio() {
        when(mfaRepository.possuiMfaAtivo(USER_ID)).thenReturn(false);

        MfaService.ResultadoLogin resultado = service.iniciarLogin(cliente);

        assertThat(resultado.mfaNecessario()).isFalse();
        assertThat(resultado.conta()).isSameAs(cliente);
        assertThat(resultado.tokenDesafio()).isNull();
        verify(mfaRepository, never()).criarDesafio(any(), anyString());
    }

    @Test
    void loginDeGerenteExigeCadastroEListaMetodosConformeEmailVerificado() {
        ContaAutenticada gerente = new ContaAutenticada(USER_ID, "Gerente QA", cliente.email(), "hash", "ACTIVE",
                null, List.of("GERENTE"), false);
        when(mfaRepository.possuiMfaAtivo(USER_ID)).thenReturn(false);
        when(usuarioRepository.emailVerificado(USER_ID)).thenReturn(true);

        MfaService.ResultadoLogin resultado = service.iniciarLogin(gerente);

        assertThat(resultado.mfaNecessario()).isTrue();
        assertThat(resultado.cadastroMfaNecessario()).isTrue();
        assertThat(resultado.metodosMfa()).containsExactly("TOTP", "EMAIL");
        verify(mfaRepository).criarDesafio(eq(USER_ID), anyString());
    }

    @Test
    void chaveDeCriptografiaAusenteImpedeCadastroTotpSemPersistirSegredo() {
        MfaService semChave = new MfaService(mfaRepository, usuarioRepository, emailTransacional, "");
        when(mfaRepository.buscarDesafio(TOKEN)).thenReturn(Optional.of(desafio()));
        when(usuarioRepository.exigirPorId(USER_ID)).thenReturn(cliente);
        when(mfaRepository.possuiMfaAtivo(USER_ID)).thenReturn(false);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> semChave.iniciarCadastroTotp(TOKEN))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));

        verify(mfaRepository, never()).salvarTotpPendente(any(), any());
    }

    @Test
    void cadastroTotpPersisteSegredoCifradoEEmiteUriOtpauth() {
        when(mfaRepository.buscarDesafio(TOKEN)).thenReturn(Optional.of(desafio()));
        when(usuarioRepository.exigirPorId(USER_ID)).thenReturn(cliente);
        when(mfaRepository.possuiMfaAtivo(USER_ID)).thenReturn(false);

        MfaService.InicioTotp inicio = service.iniciarCadastroTotp(TOKEN);

        assertThat(inicio.uriOtpauth()).startsWith("otpauth://totp/")
                .contains("issuer=Barbearias", "algorithm=SHA1", "digits=6", "period=30");
        assertThat(inicio.segredo()).matches("[A-Z2-7]{32}");
        ArgumentCaptor<byte[]> cifrado = ArgumentCaptor.forClass(byte[].class);
        verify(mfaRepository).salvarTotpPendente(eq(USER_ID), cifrado.capture());
        assertThat(new String(cifrado.getValue())).doesNotContain(inicio.segredo());
        assertThat(cifrado.getValue()).isNotEmpty();
    }

    @Test
    void codigoTotpInvalidoIncrementaFalhaDoDesafioERejeitaAutenticacao() {
        DesafioMfa desafio = desafio();
        when(mfaRepository.buscarDesafio(TOKEN)).thenReturn(Optional.of(desafio));
        when(usuarioRepository.exigirPorId(USER_ID)).thenReturn(cliente);
        when(mfaRepository.totpAtivo(USER_ID)).thenReturn(true);
        when(mfaRepository.possuiMfaAtivo(USER_ID)).thenReturn(false);
        MfaService.InicioTotp inicio = service.iniciarCadastroTotp(TOKEN);
        ArgumentCaptor<byte[]> segredoCifrado = ArgumentCaptor.forClass(byte[].class);
        verify(mfaRepository).salvarTotpPendente(eq(USER_ID), segredoCifrado.capture());
        when(mfaRepository.buscarTotpCifrado(USER_ID)).thenReturn(Optional.of(segredoCifrado.getValue()));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.verificar(TOKEN, "abcdef", null, "TOTP"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));

        assertThat(inicio.segredo()).isNotBlank();
        verify(mfaRepository).falhaDesafio(desafio.id());
        verify(mfaRepository, never()).consumirDesafio(desafio.id());
    }

    @Test
    void desafioExpiradoOuReutilizadoNaoPermiteVerificacao() {
        when(mfaRepository.buscarDesafio(TOKEN)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.verificar(TOKEN, "123456", null, "EMAIL"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));

        verify(usuarioRepository, never()).exigirPorId(any());
    }

    @Test
    void codigoRecuperacaoNormalizaFormatoAntesDeConsumirHash() {
        DesafioMfa desafio = desafio();
        when(mfaRepository.buscarDesafio(TOKEN)).thenReturn(Optional.of(desafio));
        when(usuarioRepository.exigirPorId(USER_ID)).thenReturn(cliente);
        when(mfaRepository.consumirCodigoRecuperacao(eq(USER_ID), anyString())).thenReturn(false);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.verificar(TOKEN, null, "abcd-1234", "TOTP"));

        ArgumentCaptor<String> hashCapturado = ArgumentCaptor.forClass(String.class);
        verify(mfaRepository).consumirCodigoRecuperacao(eq(USER_ID), hashCapturado.capture());
        assertThat(hashCapturado.getValue()).hasSize(64).doesNotContain("ABCD-1234");
        verify(mfaRepository).falhaDesafio(desafio.id());
    }

    @Test
    void codigoEmailNaoPodeSerUsadoSemMetodoAtivo() {
        when(mfaRepository.buscarDesafio(TOKEN)).thenReturn(Optional.of(desafio()));
        when(usuarioRepository.exigirPorId(USER_ID)).thenReturn(cliente);
        when(mfaRepository.emailMfaAtivo(USER_ID)).thenReturn(false);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.verificar(TOKEN, "123456", null, "EMAIL"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));

        verify(mfaRepository, never()).consumirCodigoEmail(any(), anyString(), anyString(), any());
    }

    private DesafioMfa desafio() {
        return new DesafioMfa(UUID.randomUUID(), USER_ID, Instant.now().plusSeconds(60), 0);
    }
}
