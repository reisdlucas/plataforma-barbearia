package br.com.plataformabarbearias.barbearias.dto;

import br.com.plataformabarbearias.autenticacao.dto.ConviteResponse;

public record CadastroBarbeariaResponse(BarbeariaResponse barbearia, ConviteResponse conviteGerente) {
}
