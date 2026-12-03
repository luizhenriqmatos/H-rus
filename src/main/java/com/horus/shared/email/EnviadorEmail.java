package com.horus.shared.email;

/** Envia e-mails transacionais (convite, recuperação de senha). */
public interface EnviadorEmail {

    void enviar(Mensagem mensagem);
}
