package br.com.plataformabarbearias.barbearias.dto;

import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository.Convite;
import java.time.Instant;
import java.util.UUID;

public record ConviteMembroResponse(UUID id, String email, String papel, Instant expiraEm) {

    public static ConviteMembroResponse de(Convite convite) {
        return new ConviteMembroResponse(convite.id(), convite.email(), convite.papel(), convite.expiraEm());
    }
}
