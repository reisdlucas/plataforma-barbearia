package br.com.plataformabarbearias.autenticacao.service;

import java.util.UUID;

public record ConviteAceitoEvent(UUID invitationId, UUID userId, String email, String role,
        UUID barbershopId, UUID invitedBy, String invitedName) {
}
