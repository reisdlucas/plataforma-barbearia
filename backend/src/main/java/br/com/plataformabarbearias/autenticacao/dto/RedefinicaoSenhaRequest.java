package br.com.plataformabarbearias.autenticacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RedefinicaoSenhaRequest(
        @NotBlank @Size(max = 128) String token,
        @NotBlank @Size(max = 256) String novaSenha) {
}
