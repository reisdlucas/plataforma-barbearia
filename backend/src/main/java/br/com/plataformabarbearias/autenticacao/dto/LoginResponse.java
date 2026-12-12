package br.com.plataformabarbearias.autenticacao.dto;

import br.com.plataformabarbearias.autenticacao.service.MfaService.ResultadoLogin;
import java.util.List;

public record LoginResponse(boolean mfaNecessario, boolean cadastroMfaNecessario,
        String tokenDesafio, ContaResponse conta, List<String> codigosRecuperacao, List<String> metodosMfa) {

    public static LoginResponse de(ResultadoLogin resultado) {
        ContaResponse conta = resultado.conta() == null ? null : ContaResponse.de(resultado.conta());
        return new LoginResponse(resultado.mfaNecessario(), resultado.cadastroMfaNecessario(),
                resultado.tokenDesafio(), conta, resultado.codigosRecuperacao(), resultado.metodosMfa());
    }
}
