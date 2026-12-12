package br.com.plataformabarbearias.autenticacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroTotpRequest(
        @NotBlank @Size(max = 128) String tokenDesafio,
        @NotBlank @Size(min = 6, max = 6) String codigo) {
}
