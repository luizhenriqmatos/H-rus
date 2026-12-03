package com.horus.shared.email;

import java.util.Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Escolhe como enviar e-mail. Com usuário e senha SMTP definidos, envia de verdade; sem eles, só registra
 * o assunto. A senha de app do Gmail costuma ser copiada com espaços ("abcd efgh ijkl mnop"): os espaços
 * são removidos aqui.
 */
@Configuration
class EmailConfig {

    @Bean
    EnviadorEmail enviadorEmail(
            @Value("${horus.smtp.host:smtp.gmail.com}") String host,
            @Value("${horus.smtp.porta:587}") int porta,
            @Value("${horus.smtp.usuario:}") String usuario,
            @Value("${horus.smtp.senha:}") String senha,
            @Value("${horus.smtp.tls:true}") boolean tls) {
        if (host.isBlank() || (tls && (usuario.isBlank() || senha.isBlank()))) {
            return new EnviadorSoRegistro();
        }
        JavaMailSenderImpl correio = new JavaMailSenderImpl();
        correio.setHost(host);
        correio.setPort(porta);
        correio.setDefaultEncoding("UTF-8");
        Properties propriedades = correio.getJavaMailProperties();
        propriedades.put("mail.smtp.connectiontimeout", "10000");
        propriedades.put("mail.smtp.timeout", "10000");
        propriedades.put("mail.smtp.writetimeout", "10000");
        if (tls) {
            correio.setUsername(usuario.strip());
            correio.setPassword(senha.replace(" ", ""));
            propriedades.put("mail.smtp.auth", "true");
            propriedades.put("mail.smtp.starttls.enable", "true");
            propriedades.put("mail.smtp.starttls.required", "true");
        }
        String remetente = usuario.isBlank() ? "nao-responda@horus.local" : usuario.strip();
        return new EnviadorSmtp(correio, remetente);
    }
}
