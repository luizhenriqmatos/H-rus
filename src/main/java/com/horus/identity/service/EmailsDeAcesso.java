package com.horus.identity.service;

import com.horus.shared.email.EnviadorEmail;
import com.horus.shared.email.Mensagem;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** Textos dos e-mails de convite e de redefinição de senha. */
@Component
class EmailsDeAcesso {

    private final EnviadorEmail enviador;
    private final String urlPublica;

    EmailsDeAcesso(EnviadorEmail enviador, @Value("${horus.url-publica}") String urlPublica) {
        this.enviador = enviador;
        this.urlPublica = urlPublica.replaceAll("/+$", "");
    }

    void convite(String para, String empresa, String quemConvidou, String token) {
        String link = urlPublica + "/convite?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        String texto = """
                %s convidou você para acessar as câmeras de %s no Hórus, o Sentinela.

                Para criar seu acesso, abra o link abaixo (vale por 72 horas e funciona uma única vez):
                %s

                Se você não esperava este convite, ignore este e-mail.
                """.formatted(quemConvidou, empresa, link);
        enviador.enviar(new Mensagem(
                para,
                "Convite para o Hórus: " + empresa,
                texto,
                html(
                        "Você foi convidado",
                        HtmlUtils.htmlEscape(quemConvidou) + " convidou você para acessar as câmeras de <strong>"
                                + HtmlUtils.htmlEscape(empresa) + "</strong>.",
                        "Criar meu acesso",
                        link,
                        "O link vale por 72 horas e funciona uma única vez. Se você não esperava este convite,"
                                + " ignore este e-mail.")));
    }

    void redefinirSenha(String para, String token) {
        String link = urlPublica + "/senha/nova?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        String texto = """
                Recebemos um pedido para redefinir a senha da sua conta no Hórus.

                Para escolher uma nova senha, abra o link abaixo (vale por 30 minutos e funciona uma única vez):
                %s

                Se não foi você, ignore este e-mail: sua senha continua a mesma.
                """.formatted(link);
        enviador.enviar(new Mensagem(
                para,
                "Redefinir sua senha do Hórus",
                texto,
                html(
                        "Redefinir senha",
                        "Recebemos um pedido para redefinir a senha da sua conta.",
                        "Escolher nova senha",
                        link,
                        "O link vale por 30 minutos e funciona uma única vez. Se não foi você, ignore este"
                                + " e-mail: sua senha continua a mesma.")));
    }

    void confirmarEmailNovo(String para, String token) {
        String link = urlPublica + "/conta/email/confirmar?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        String texto = """
                Você pediu para usar este endereço na sua conta do Hórus.

                Para confirmar, abra o link abaixo (vale por 24 horas e funciona uma única vez):
                %s

                Se não foi você, ignore este e-mail: nada muda na conta.
                """.formatted(link);
        enviador.enviar(new Mensagem(
                para,
                "Confirme seu novo e-mail no Hórus",
                texto,
                html(
                        "Confirme seu novo e-mail",
                        "Você pediu para usar este endereço na sua conta do Hórus.",
                        "Confirmar e-mail",
                        link,
                        "O link vale por 24 horas e funciona uma única vez. Se não foi você, ignore este e-mail.")));
    }

    void avisoEmailTrocado(String para, String novo) {
        String texto = """
                O e-mail da sua conta do Hórus foi trocado para %s.

                Se não foi você, responda a este e-mail ou fale com o dono da sua empresa no Hórus imediatamente.
                """.formatted(novo);
        enviador.enviar(new Mensagem(para, "O e-mail da sua conta do Hórus foi trocado", texto, null));
    }

    private static String html(String titulo, String paragrafo, String botao, String link, String rodape) {
        String l = HtmlUtils.htmlEscape(link);
        return """
                <div style="background:#000;padding:32px 16px;font-family:Inter,Arial,sans-serif">
                  <div style="max-width:480px;margin:0 auto;background:#0e0f11;border-radius:12px;padding:32px;color:#cfcfd3">
                    <p style="margin:0 0 24px;color:#fff;font-weight:600">Hórus, o Sentinela</p>
                    <h1 style="margin:0 0 12px;color:#fff;font-size:24px;font-weight:500">%s</h1>
                    <p style="margin:0 0 24px;font-size:15px;line-height:1.5">%s</p>
                    <a href="%s" style="display:inline-block;background:#eef35f;color:#000;text-decoration:none;font-weight:500;padding:13px 22px;border-radius:50px">%s</a>
                    <p style="margin:24px 0 0;font-size:12px;color:#8d8d96;line-height:1.5">%s</p>
                    <p style="margin:12px 0 0;font-size:12px;color:#8d8d96;word-break:break-all">%s</p>
                  </div>
                </div>
                """.formatted(titulo, paragrafo, l, botao, rodape, l);
    }
}
