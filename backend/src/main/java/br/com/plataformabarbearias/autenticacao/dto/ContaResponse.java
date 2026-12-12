package br.com.plataformabarbearias.autenticacao.dto;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import java.util.List;
import java.util.UUID;

public record ContaResponse(UUID id, String nome, String email, List<String> papeis, boolean senhaExpirada) {

    public static ContaResponse de(ContaAutenticada conta) {
        return new ContaResponse(conta.id(), conta.nome(), conta.email(), conta.papeis(), conta.senhaExpirada());
    }
}
