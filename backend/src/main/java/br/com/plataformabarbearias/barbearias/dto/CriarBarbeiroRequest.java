package br.com.plataformabarbearias.barbearias.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CriarBarbeiroRequest(
        @NotBlank @Size(max = 160) String nome,
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Pattern(regexp = "[+0-9() .-]{8,24}") String telefone) {
}
