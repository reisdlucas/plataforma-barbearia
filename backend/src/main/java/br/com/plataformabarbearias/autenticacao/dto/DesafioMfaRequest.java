package br.com.plataformabarbearias.autenticacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DesafioMfaRequest(
        @NotBlank @Size(max = 128) String tokenDesafio,
        @Size(max = 16) String codigo,
        @Size(max = 64) String codigoRecuperacao,
        @Size(max = 16) String metodo) {
}
