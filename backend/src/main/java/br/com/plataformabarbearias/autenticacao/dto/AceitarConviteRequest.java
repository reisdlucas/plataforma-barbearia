package br.com.plataformabarbearias.autenticacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AceitarConviteRequest(
        @NotBlank @Size(max = 128) String token,
        @NotBlank @Size(max = 160) String nome,
        @NotBlank @Size(max = 256) String senha,
        @NotBlank @Size(max = 40) String versaoTermos,
        @NotBlank @Size(max = 40) String versaoPrivacidade) {
}
