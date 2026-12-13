package br.com.plataformabarbearias.autenticacao.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

@ExtendWith(MockitoExtension.class)
class BootstrapAdministradorInicialTest {

    @Mock private AutenticacaoService autenticacaoService;

    @Test
    void configuracaoVaziaNaoCriaAdministrador() {
        BootstrapAdministradorInicial bootstrap = bootstrap("", "", "", "", "");

        assertThatCode(() -> bootstrap.run(new DefaultApplicationArguments())).doesNotThrowAnyException();
        verify(autenticacaoService, never()).criarAdministradorInicial(
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void configuracaoParcialFalhaFechada() {
        BootstrapAdministradorInicial bootstrap = bootstrap("Admin", "", "", "", "");

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> bootstrap.run(new DefaultApplicationArguments()))
                .withMessageContaining("Configure os dados do administrador");
    }

    @Test
    void configuracaoCompletaInicializaUmaContaComVersoesDeConsentimento() {
        BootstrapAdministradorInicial bootstrap = bootstrap("Admin QA", "qa@example.invalid", "SenhaForte123!",
                "termos-v1", "privacidade-v1");

        bootstrap.run(new DefaultApplicationArguments());

        verify(autenticacaoService).criarAdministradorInicial("Admin QA", "qa@example.invalid", "SenhaForte123!",
                "termos-v1", "privacidade-v1");
    }

    private BootstrapAdministradorInicial bootstrap(String nome, String email, String senha,
            String termos, String privacidade) {
        return new BootstrapAdministradorInicial(autenticacaoService, nome, email, senha, termos, privacidade);
    }
}
