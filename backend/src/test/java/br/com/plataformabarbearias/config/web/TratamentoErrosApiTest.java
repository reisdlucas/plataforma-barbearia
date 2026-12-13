package br.com.plataformabarbearias.config.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

class TratamentoErrosApiTest {

    private final TratamentoErrosApi tratamento = new TratamentoErrosApi();

    @Test
    void respostaDeErroDeNegocioPadronizaStatusEConteudo() {
        var response = tratamento.tratarStatus(new ResponseStatusException(HttpStatus.CONFLICT, "Conflito de teste"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody().getTitle()).isEqualTo("Conflict");
        assertThat(response.getBody().getDetail()).isEqualTo("Conflito de teste");
    }

    @Test
    void acessoNegadoNaoExpõeInformacaoInterna() {
        var response = tratamento.tratarAcessoNegado(new AccessDeniedException("detalhe interno"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().getDetail()).doesNotContain("detalhe interno")
                .isEqualTo("Você não tem permissão para esta operação");
    }
}
