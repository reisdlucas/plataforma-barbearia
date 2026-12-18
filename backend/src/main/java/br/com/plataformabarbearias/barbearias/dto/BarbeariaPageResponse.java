package br.com.plataformabarbearias.barbearias.dto;

import java.util.List;

public record BarbeariaPageResponse(List<BarbeariaResponse> itens, int pagina, int tamanho, long total) {
}
