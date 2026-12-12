package br.com.plataformabarbearias.autenticacao.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CriarConviteRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(max = 32) String papel,
        UUID barbershopId) {
}
