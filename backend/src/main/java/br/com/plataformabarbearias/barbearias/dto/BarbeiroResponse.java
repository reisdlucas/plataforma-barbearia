package br.com.plataformabarbearias.barbearias.dto;

import java.util.UUID;

public record BarbeiroResponse(UUID id, UUID usuarioId, String nome, String email,
        String telefone, String biografia, String fotoUrl, String status) {
}
