package br.com.plataformabarbearias.autenticacao.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroClienteRequest(
        @NotBlank @Size(max = 160) String nome,
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(max = 256) String senha,
        @NotBlank @Size(max = 40) String versaoTermos,
        @NotBlank @Size(max = 40) String versaoPrivacidade) {
}
