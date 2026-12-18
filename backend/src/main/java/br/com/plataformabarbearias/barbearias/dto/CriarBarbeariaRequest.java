package br.com.plataformabarbearias.barbearias.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CriarBarbeariaRequest(
        @NotBlank @Size(max = 160) String nome,
        @Pattern(regexp = "^$|[0-9./-]{14,18}") String cnpj,
        @NotBlank @Pattern(regexp = "[+0-9() .-]{8,24}") String telefone,
        @Email @Size(max = 320) String email,
        @NotBlank @Pattern(regexp = "[0-9.-]{8,10}") String cep,
        @NotBlank @Size(max = 180) String logradouro,
        @NotBlank @Size(max = 32) String numero,
        @Size(max = 120) String complemento,
        @NotBlank @Size(max = 120) String bairro,
        @NotBlank @Size(max = 120) String cidade,
        @NotBlank @Pattern(regexp = "[a-zA-Z]{2}") String uf,
        @NotBlank @Size(max = 64) String fusoHorario,
        @Valid @jakarta.validation.constraints.NotNull GerenteRequest gerente) {

    public record GerenteRequest(
            @NotBlank @Size(max = 160) String nome,
            @NotBlank @Pattern(regexp = "[0-9.-]{11,14}") String cpf,
            @NotBlank @Pattern(regexp = "[+0-9() .-]{8,24}") String telefone,
            @NotBlank @Email @Size(max = 320) String email) {
    }
}
