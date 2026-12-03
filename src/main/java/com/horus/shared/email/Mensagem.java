package com.horus.shared.email;

/** E-mail a enviar: texto simples (sempre) e HTML (opcional). */
public record Mensagem(String para, String assunto, String texto, String html) {}
