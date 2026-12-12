package br.com.plataformabarbearias.autenticacao.dto;

import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository.Convite;
import java.time.Instant;
import java.util.UUID;

public record ConviteResponse(UUID id, String email, String papel, UUID barbershopId, Instant expiraEm) {

    public static ConviteResponse de(Convite convite) {
        return new ConviteResponse(convite.id(), convite.email(), convite.papel(),
                convite.barbershopId(), convite.expiraEm());
    }
}
