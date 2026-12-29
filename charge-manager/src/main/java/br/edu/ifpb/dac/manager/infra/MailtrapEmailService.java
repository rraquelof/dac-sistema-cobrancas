package br.edu.ifpb.dac.manager.infra;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class MailtrapEmailService {

    private static final Logger log = LoggerFactory.getLogger(MailtrapEmailService.class);

    private final JavaMailSender mailSender;
    private final String username;
    private final String password;
    private final String fromEmail;

    public MailtrapEmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String username,
            @Value("${spring.mail.password:}") String password,
            @Value("${mailtrap.from-email:noreply@dac-cobrancas.com}") String fromEmail
    ) {
        this.mailSender = mailSender;
        this.username = username;
        this.password = password;
        this.fromEmail = fromEmail;
    }

    public boolean enviar(String destinatario, String assunto, String corpo) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            log.warn("Credenciais SMTP do Mailtrap nao configuradas; e-mail para {} nao enviado.", destinatario);
            return false;
        }
        if (destinatario == null || destinatario.isBlank()) {
            log.warn("Destinatario vazio; e-mail nao enviado.");
            return false;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(destinatario);
            message.setSubject(assunto == null ? "Notificacao de cobranca" : assunto);
            message.setText(corpo == null ? "" : corpo);

            mailSender.send(message);
            log.info("E-mail enviado via Mailtrap SMTP para {} (assunto={})", destinatario, assunto);
            return true;
        } catch (Exception ex) {
            log.warn("Falha ao enviar e-mail via Mailtrap SMTP para {}: {}", destinatario, ex.getMessage());
            return false;
        }
    }
}
