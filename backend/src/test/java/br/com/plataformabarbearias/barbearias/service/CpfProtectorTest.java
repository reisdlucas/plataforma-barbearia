package br.com.plataformabarbearias.barbearias.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class CpfProtectorTest {

    private static final String CHAVE = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void protegeCpfComCifraAleatoriaEFingerprintEstavel() {
        CpfProtector protector = new CpfProtector(CHAVE);

        CpfProtector.CpfProtegido primeiro = protector.proteger("123.456.789-09");
        CpfProtector.CpfProtegido segundo = protector.proteger("12345678909");

        assertThat(primeiro.cifrado()).isNotEqualTo(segundo.cifrado());
        assertThat(primeiro.fingerprint()).isEqualTo(segundo.fingerprint()).hasSize(64)
                .doesNotContain("12345678909");
    }

    @Test
    void rejeitaCpfRepetidoOuComDigitoVerificadorIncorreto() {
        CpfProtector protector = new CpfProtector(CHAVE);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> protector.proteger("111.111.111-11"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> protector.proteger("12345678900"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void impedeCadastroSeChaveDeProtecaoNaoEstiverConfigurada() {
        CpfProtector protector = new CpfProtector("");

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> protector.proteger("12345678909"))
                .satisfies(erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
