package br.com.plataformabarbearias.barbearias.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AtualizarPerfilBarbeiroRequest(
        @NotBlank @Size(max = 160) String nomePublico,
        @Size(max = 2000) String biografia,
        @Pattern(regexp = "^$|https://.{1,990}") @Size(max = 1000) String fotoUrl) {
}
