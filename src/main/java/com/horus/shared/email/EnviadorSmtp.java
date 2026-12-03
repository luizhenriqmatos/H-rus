package com.horus.shared.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

/** Envio real por SMTP (Gmail em produção, Mailpit em desenvolvimento). */
class EnviadorSmtp implements EnviadorEmail {

    private static final Logger LOG = LoggerFactory.getLogger(EnviadorSmtp.class);

    private final JavaMailSender correio;
    private final String remetente;

    EnviadorSmtp(JavaMailSender correio, String remetente) {
        this.correio = correio;
        this.remetente = remetente;
    }

    @Override
    public void enviar(Mensagem mensagem) {
        try {
            MimeMessage mime = correio.createMimeMessage();
            MimeMessageHelper ajudante = new MimeMessageHelper(mime, mensagem.html() != null, "UTF-8");
            ajudante.setFrom(remetente, "Hórus, o Sentinela");
            ajudante.setTo(mensagem.para());
            ajudante.setSubject(mensagem.assunto());
            if (mensagem.html() != null) {
                ajudante.setText(mensagem.texto(), mensagem.html());
            } else {
                ajudante.setText(mensagem.texto());
            }
            correio.send(mime);
            // Nunca registrar o corpo: ele contém links com token de acesso.
            LOG.info("E-mail enviado: assunto=\"{}\"", mensagem.assunto());
        } catch (MessagingException | java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException("Não foi possível montar o e-mail", e);
        }
    }
}
