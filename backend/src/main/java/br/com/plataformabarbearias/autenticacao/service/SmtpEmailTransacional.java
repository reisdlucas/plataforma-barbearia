package br.com.plataformabarbearias.autenticacao.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class SmtpEmailTransacional implements EmailTransacional {

    private final JavaMailSender mailSender;
    private final String remetente;
    private final String urlPublica;

    public SmtpEmailTransacional(JavaMailSender mailSender,
            @Value("${MAIL_FROM:no-reply@barbearias.local}") String remetente,
            @Value("${APP_PUBLIC_URL:http://localhost:4200}") String urlPublica) {
        this.mailSender = mailSender;
        this.remetente = remetente;
        this.urlPublica = urlPublica.replaceAll("/$", "");
    }

    @Override
    public void enviarRecuperacaoSenha(String email, String token) {
        String link = urlPublica + "/recuperar-senha?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        enviar(email, "Recuperação de senha", "Use o link a seguir para redefinir sua senha em até 30 minutos:\n\n"
                + link + "\n\nSe você não solicitou esta alteração, ignore esta mensagem.");
    }

    @Override
    public void enviarConvite(String email, String token) {
        String link = urlPublica + "/aceitar-convite?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        enviar(email, "Convite para a Plataforma de Barbearias", "Aceite o convite usando o link a seguir:\n\n"
                + link + "\n\nO link expira conforme o prazo de validade configurado na plataforma.");
    }

    @Override
    public void enviarCodigoMfa(String email, String codigo) {
        enviar(email, "Código de autenticação", "Seu código de autenticação é " + codigo
                + ". Ele expira em cinco minutos e pode ser utilizado uma única vez.");
    }

    @Override
    public void enviarCodigoVerificacao(String email, String codigo) {
        enviar(email, "Confirmação de endereço de e-mail", "Seu código de confirmação é " + codigo
                + ". Ele expira em dez minutos e pode ser utilizado uma única vez.");
    }

    @Override
    public void enviarAlertaBloqueio(String email) {
        enviar(email, "Alerta de segurança",
                "Sua conta foi bloqueada temporariamente após tentativas incorretas de login.");
    }

    @Override
    public void enviarAlertaNovoDispositivo(String email) {
        enviar(email, "Novo acesso à sua conta",
                "Detectamos um login em um novo dispositivo ou navegador.");
    }

    @Override
    public void enviarAlertaAlteracaoSenha(String email) {
        enviar(email, "Senha alterada", "A senha da sua conta foi alterada. "
                + "Se você não reconhece esta ação, redefina-a.");
    }

    private void enviar(String destinatario, String assunto, String conteudo) {
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(remetente);
        mensagem.setTo(destinatario);
        mensagem.setSubject(assunto);
        mensagem.setText(conteudo);
        mailSender.send(mensagem);
    }
}
