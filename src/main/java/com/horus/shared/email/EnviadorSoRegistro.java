package com.horus.shared.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Usado quando o SMTP não está configurado (ex.: prévias da Vercel). Não envia nada e só registra o
 * assunto: links com token nunca vão para o log.
 */
class EnviadorSoRegistro implements EnviadorEmail {

    private static final Logger LOG = LoggerFactory.getLogger(EnviadorSoRegistro.class);

    @Override
    public void enviar(Mensagem mensagem) {
        LOG.warn("SMTP não configurado; e-mail NÃO enviado: assunto=\"{}\"", mensagem.assunto());
    }
}
