package br.com.plataformabarbearias.barbearias.entity;

import br.com.plataformabarbearias.barbearias.dto.BarbeiroResponse;
import java.util.UUID;

public record Barbeiro(UUID id, UUID usuarioId, String nome, String email, String telefone,
        String biografia, String fotoUrl, String status) {

    public BarbeiroResponse toResponse() {
        return new BarbeiroResponse(id, usuarioId, nome, email, telefone, biografia, fotoUrl, status);
    }
}
