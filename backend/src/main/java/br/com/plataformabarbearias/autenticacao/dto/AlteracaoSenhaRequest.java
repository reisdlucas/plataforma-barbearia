package br.com.plataformabarbearias.autenticacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AlteracaoSenhaRequest(
        @NotBlank @Size(max = 256) String senhaAtual,
        @NotBlank @Size(max = 256) String novaSenha) {
}
