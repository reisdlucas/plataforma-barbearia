package br.com.plataformabarbearias.barbearias.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AlterarStatusRequest(@NotBlank @Pattern(regexp = "ACTIVE|SUSPENDED") String status) {
}
