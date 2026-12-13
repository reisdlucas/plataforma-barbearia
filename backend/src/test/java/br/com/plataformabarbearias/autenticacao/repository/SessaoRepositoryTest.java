package br.com.plataformabarbearias.autenticacao.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SessaoRepositoryTest {

    @Test
    void hashDeSessaoUsaSha256DeterministicoSemRevelarIdentificador() {
        String identificador = "sessao-sensivel-de-teste";

        String hash = SessaoRepository.hashIdSessao(identificador);

        assertThat(hash).hasSize(64).isHexadecimal().isEqualTo(SessaoRepository.hashIdSessao(identificador))
                .isNotEqualTo(identificador);
    }
}
