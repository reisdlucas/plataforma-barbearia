package br.com.plataformabarbearias.autenticacao.dto;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository.SessaoResumo;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository.Convite;
import br.com.plataformabarbearias.autenticacao.service.MfaService.ResultadoLogin;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MapeamentoRespostasAutenticacaoTest {

    @Test
    void contaResponseNuncaExpoeHashDeSenha() {
        ContaAutenticada conta = conta();

        ContaResponse response = ContaResponse.de(conta);

        assertThat(response.id()).isEqualTo(conta.id());
        assertThat(response.nome()).isEqualTo(conta.nome());
        assertThat(response.email()).isEqualTo(conta.email());
        assertThat(response.papeis()).containsExactly("CLIENTE");
        assertThat(ContaResponse.class.getRecordComponents()).extracting("name")
                .doesNotContain("senha", "senhaHash", "token");
    }

    @Test
    void respostaDeLoginMfaNaoIncluiContaAntesDaAutenticacaoCompleta() {
        ResultadoLogin resultado = new ResultadoLogin(true, false, "desafio", null, List.of(), List.of("TOTP"));

        LoginResponse response = LoginResponse.de(resultado);

        assertThat(response.mfaNecessario()).isTrue();
        assertThat(response.conta()).isNull();
        assertThat(response.tokenDesafio()).isEqualTo("desafio");
        assertThat(response.codigosRecuperacao()).isEmpty();
    }

    @Test
    void respostasDeConviteESessaoPreservamMetadadosPublicos() {
        UUID id = UUID.randomUUID();
        Instant criadaEm = Instant.parse("2026-01-01T10:00:00Z");
        Convite convite = new Convite(id, "gerente@example.invalid", "GERENTE", UUID.randomUUID(),
                criadaEm.plusSeconds(3600), UUID.randomUUID());
        SessaoResumo sessao = new SessaoResumo(id, "QA", "Browser", "192.0.2.10", criadaEm, criadaEm.plusSeconds(30));

        ConviteResponse conviteResponse = ConviteResponse.de(convite);
        SessaoResponse sessaoResponse = SessaoResponse.de(sessao, true);

        assertThat(conviteResponse.id()).isEqualTo(id);
        assertThat(conviteResponse.expiraEm()).isEqualTo(convite.expiraEm());
        assertThat(sessaoResponse.atual()).isTrue();
        assertThat(sessaoResponse.agenteUsuario()).isEqualTo("Browser");
        assertThat(sessaoResponse.ultimaAtividade()).isAfter(sessaoResponse.criadaEm());
    }

    private ContaAutenticada conta() {
        return new ContaAutenticada(UUID.randomUUID(), "Cliente QA", "qa@example.invalid", "hash-secreto", "ACTIVE",
                null, List.of("CLIENTE"), false);
    }
}
