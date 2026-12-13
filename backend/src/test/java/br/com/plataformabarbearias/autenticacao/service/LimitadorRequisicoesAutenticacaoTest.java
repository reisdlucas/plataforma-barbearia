package br.com.plataformabarbearias.autenticacao.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class LimitadorRequisicoesAutenticacaoTest {

    @Test
    void permiteAteOLimiteERejeitaARequisicaoSeguinte() {
        LimitadorRequisicoesAutenticacao limitador = new LimitadorRequisicoesAutenticacao();

        limitador.exigirPermissao("login", "127.0.0.1", 2, Duration.ofMinutes(1));
        limitador.exigirPermissao("login", "127.0.0.1", 2, Duration.ofMinutes(1));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> limitador.exigirPermissao("login", "127.0.0.1", 2, Duration.ofMinutes(1)))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void deveIsolarContadoresPorOperacaoEOrigem() {
        LimitadorRequisicoesAutenticacao limitador = new LimitadorRequisicoesAutenticacao();
        limitador.exigirPermissao("login", "ip-1", 1, Duration.ofMinutes(1));

        assertThatCode(() -> limitador.exigirPermissao("login", "ip-2", 1, Duration.ofMinutes(1)))
                .doesNotThrowAnyException();
        assertThatCode(() -> limitador.exigirPermissao("recuperacao", "ip-1", 1, Duration.ofMinutes(1)))
                .doesNotThrowAnyException();
    }

    @Test
    void requisicoesConcorrentesNaoDevemUltrapassarOLimite() throws Exception {
        LimitadorRequisicoesAutenticacao limitador = new LimitadorRequisicoesAutenticacao();
        int total = 24;
        CountDownLatch inicio = new CountDownLatch(1);
        AtomicInteger permitidas = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(total)) {
            for (int indice = 0; indice < total; indice++) {
                executor.submit(() -> {
                    inicio.await();
                    try {
                        limitador.exigirPermissao("login", "ip-concorrente", 5, Duration.ofMinutes(1));
                        permitidas.incrementAndGet();
                    } catch (ResponseStatusException ignorada) {
                        // Requisições além do limite são o resultado esperado.
                    }
                    return null;
                });
            }
            inicio.countDown();
        }

        org.assertj.core.api.Assertions.assertThat(permitidas).hasValue(5);
    }
}
