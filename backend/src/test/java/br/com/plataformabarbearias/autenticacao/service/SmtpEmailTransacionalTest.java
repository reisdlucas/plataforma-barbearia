package br.com.plataformabarbearias.autenticacao.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class SmtpEmailTransacionalTest {

    @Mock private JavaMailSender mailSender;

    @Test
    void recuperacaoMontaLinkCodificadoEUsaRemetenteConfigurado() {
        SmtpEmailTransacional email = new SmtpEmailTransacional(mailSender, "no-reply@example.invalid",
                "https://barbearias.example/ ".trim());

        email.enviarRecuperacaoSenha("qa@example.invalid", "token + teste");

        SimpleMailMessage mensagem = mensagemEnviada();
        assertThat(mensagem.getFrom()).isEqualTo("no-reply@example.invalid");
        assertThat(mensagem.getTo()).containsExactly("qa@example.invalid");
        assertThat(mensagem.getSubject()).isEqualTo("Recuperação de senha");
        assertThat(mensagem.getText()).contains("https://barbearias.example/recuperar-senha?token=token+%2B+teste");
        assertThat(mensagem.getText()).doesNotContain("token + teste");
    }

    @Test
    void conviteApontaParaFluxoDeAceite() {
        SmtpEmailTransacional email = new SmtpEmailTransacional(mailSender, "no-reply@example.invalid",
                "https://barbearias.example/");

        email.enviarConvite("gerente@example.invalid", "token-convite");

        SimpleMailMessage mensagem = mensagemEnviada();
        assertThat(mensagem.getSubject()).contains("Convite");
        assertThat(mensagem.getText()).contains("/aceitar-convite?token=token-convite");
    }

    @Test
    void codigosDeSegurancaEAlertasNaoReutilizamConteudosDeOutroTipo() {
        SmtpEmailTransacional email = new SmtpEmailTransacional(mailSender, "no-reply@example.invalid",
                "http://localhost:4200");

        email.enviarCodigoMfa("qa@example.invalid", "012345");

        SimpleMailMessage mensagem = mensagemEnviada();
        assertThat(mensagem.getSubject()).isEqualTo("Código de autenticação");
        assertThat(mensagem.getText()).contains("012345", "cinco minutos", "uma única vez");
    }

    private SimpleMailMessage mensagemEnviada() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }
}
