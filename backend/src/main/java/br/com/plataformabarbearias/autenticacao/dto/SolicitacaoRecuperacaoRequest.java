package br.com.plataformabarbearias.autenticacao.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitacaoRecuperacaoRequest(
        @NotBlank @Email @Size(max = 320) String email) {
}
