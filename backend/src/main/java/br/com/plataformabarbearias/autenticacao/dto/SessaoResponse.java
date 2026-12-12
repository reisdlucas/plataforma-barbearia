package br.com.plataformabarbearias.autenticacao.dto;

import br.com.plataformabarbearias.autenticacao.repository.SessaoRepository.SessaoResumo;
import java.time.Instant;
import java.util.UUID;

public record SessaoResponse(UUID id, String dispositivo, String agenteUsuario, String ip,
        Instant criadaEm, Instant ultimaAtividade, boolean atual) {

    public static SessaoResponse de(SessaoResumo sessao, boolean atual) {
        return new SessaoResponse(sessao.id(), sessao.dispositivo(), sessao.agenteUsuario(),
                sessao.ip(), sessao.criadaEm(), sessao.ultimaAtividade(), atual);
    }
}
