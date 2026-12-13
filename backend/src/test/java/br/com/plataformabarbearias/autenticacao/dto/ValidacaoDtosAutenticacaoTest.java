package br.com.plataformabarbearias.autenticacao.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ValidacaoDtosAutenticacaoTest {

    private static jakarta.validation.ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void criarValidador() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void fecharValidador() {
        factory.close();
    }

    @Test
    void deveRejeitarCadastroComCamposObrigatoriosInvalidos() {
        CadastroClienteRequest cadastro = new CadastroClienteRequest(" ", "email-invalido", " ", "", "v1");

        assertThat(validator.validate(cadastro)).extracting(erro -> erro.getPropertyPath().toString())
                .contains("nome", "email", "senha", "versaoTermos");
    }

    @Test
    void deveAceitarCadastroNosLimitesDosCamposDeComprimento() {
        CadastroClienteRequest cadastro = new CadastroClienteRequest("N".repeat(160),
                "qa@example.invalid",
                "S".repeat(256), "T".repeat(40), "P".repeat(40));

        assertThat(validator.validate(cadastro)).isEmpty();
        assertInvalid(new CadastroClienteRequest("N".repeat(161), "qa@example.invalid", "senha", "v1", "v1"));
    }

    @Test
    void deveValidarCredenciaisEmailETamanho() {
        assertInvalid(new LoginRequest("sem-arroba", "senha"));
        assertInvalid(new AlteracaoSenhaRequest("", "nova"));
        assertInvalid(new SolicitacaoRecuperacaoRequest("nao-e-email"));
        assertInvalid(new RedefinicaoSenhaRequest("", ""));
    }

    @Test
    void deveValidarTokensCodigosEPoliticaDeConvite() {
        assertInvalid(new AceitarConviteRequest("", "Nome", "Senha", "v1", "v1"));
        assertInvalid(new CadastroTotpRequest("desafio", "123"));
        assertInvalid(new DesafioMfaRequest("", null, null, null));
        assertInvalid(new CriarConviteRequest("email-invalido", "GERENTE", null));
    }

    @Test
    void camposOpcionaisDeDesafioMfaPodemFaltarMasRespeitamLimites() {
        DesafioMfaRequest valido = new DesafioMfaRequest("token", null, null, null);
        DesafioMfaRequest codigoExcessivo = new DesafioMfaRequest("token", "1".repeat(17), null, null);

        assertThat(validator.validate(valido)).isEmpty();
        assertInvalid(codigoExcessivo);
    }

    private void assertInvalid(Object request) {
        assertThat(validator.validate(request)).as("DTO inválido: %s", request.getClass().getSimpleName())
                .isNotEmpty();
    }
}
