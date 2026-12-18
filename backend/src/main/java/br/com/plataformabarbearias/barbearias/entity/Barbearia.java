package br.com.plataformabarbearias.barbearias.entity;

import br.com.plataformabarbearias.barbearias.dto.BarbeariaResponse;
import java.util.UUID;

public record Barbearia(UUID id, String nome, String cnpj, String telefone, String email,
        String cep, String logradouro, String numero, String complemento, String bairro, String cidade,
        String uf, String fusoHorario, String descricaoPublica, String whatsapp,
        String site, String instagram, String facebook, String status, UUID criadoPor) {

    public BarbeariaResponse toResponse() {
        return new BarbeariaResponse(id, nome, cnpj, telefone, email, cep, logradouro, numero, complemento,
                bairro, cidade, uf, fusoHorario, descricaoPublica, whatsapp, site, instagram, facebook, status);
    }
}
