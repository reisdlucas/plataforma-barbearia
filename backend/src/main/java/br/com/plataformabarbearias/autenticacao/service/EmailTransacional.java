package br.com.plataformabarbearias.autenticacao.service;

public interface EmailTransacional {

    void enviarRecuperacaoSenha(String email, String token);

    void enviarConvite(String email, String token);

    void enviarCodigoMfa(String email, String codigo);

    void enviarCodigoVerificacao(String email, String codigo);

    void enviarAlertaBloqueio(String email);

    void enviarAlertaNovoDispositivo(String email);

    void enviarAlertaAlteracaoSenha(String email);
}
