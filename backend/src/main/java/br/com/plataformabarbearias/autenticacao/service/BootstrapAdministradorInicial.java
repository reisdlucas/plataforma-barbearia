package br.com.plataformabarbearias.autenticacao.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class BootstrapAdministradorInicial implements ApplicationRunner {

    private final AutenticacaoService autenticacaoService;
    private final String nome;
    private final String email;
    private final String senha;
    private final String versaoTermos;
    private final String versaoPrivacidade;

    public BootstrapAdministradorInicial(AutenticacaoService autenticacaoService,
            @Value("${BOOTSTRAP_ADMIN_NAME:}") String nome,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String senha,
            @Value("${BOOTSTRAP_TERMS_VERSION:}") String versaoTermos,
            @Value("${BOOTSTRAP_PRIVACY_VERSION:}") String versaoPrivacidade) {
        this.autenticacaoService = autenticacaoService;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
        this.versaoTermos = versaoTermos;
        this.versaoPrivacidade = versaoPrivacidade;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean nomeInformado = !nome.isBlank();
        boolean emailInformado = !email.isBlank();
        boolean senhaInformada = !senha.isBlank();
        boolean termosInformados = !versaoTermos.isBlank();
        boolean privacidadeInformada = !versaoPrivacidade.isBlank();
        if (!nomeInformado && !emailInformado && !senhaInformada
                && !termosInformados && !privacidadeInformada) {
            return;
        }
        if (!nomeInformado || !emailInformado || !senhaInformada || !termosInformados || !privacidadeInformada) {
            throw new IllegalStateException("Configure os dados do administrador e as versões dos termos em conjunto");
        }
        autenticacaoService.criarAdministradorInicial(nome, email, senha, versaoTermos, versaoPrivacidade);
    }
}
