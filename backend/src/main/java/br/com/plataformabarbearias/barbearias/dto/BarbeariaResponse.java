package br.com.plataformabarbearias.barbearias.dto;

import java.util.UUID;

public record BarbeariaResponse(UUID id, String nome, String cnpj, String telefone, String email,
        String cep, String logradouro, String numero, String complemento, String bairro, String cidade,
        String uf, String fusoHorario, String descricaoPublica, String whatsapp,
        String site, String instagram, String facebook, String status) {
}
