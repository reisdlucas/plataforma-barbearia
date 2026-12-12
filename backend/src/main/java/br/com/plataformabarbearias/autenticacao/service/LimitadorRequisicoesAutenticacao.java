package br.com.plataformabarbearias.autenticacao.service;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class LimitadorRequisicoesAutenticacao {

    private final ConcurrentHashMap<String, Janela> janelas = new ConcurrentHashMap<>();

    public synchronized void exigirPermissao(String operacao, String origem, int limite, Duration periodo) {
        long agora = System.currentTimeMillis();
        long duracao = periodo.toMillis();
        String chave = operacao + ":" + origem;
        Janela atual = janelas.get(chave);
        if (atual == null || agora - atual.inicio() >= duracao) {
            janelas.put(chave, new Janela(agora, 1));
        } else if (atual.quantidade() >= limite) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Limite de tentativas atingido; aguarde antes de tentar novamente");
        } else {
            janelas.put(chave, new Janela(atual.inicio(), atual.quantidade() + 1));
        }
        if (janelas.size() > 10_000) {
            janelas.entrySet().removeIf(entry -> agora - entry.getValue().inicio() >= duracao);
        }
    }

    private record Janela(long inicio, int quantidade) {
    }
}
