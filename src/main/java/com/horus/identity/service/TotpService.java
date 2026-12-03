package com.horus.identity.service;

import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.exceptions.QrGenerationException;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.util.Utils;
import java.time.Clock;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Códigos de 6 dígitos que mudam a cada 30 s (TOTP), compatíveis com Google Authenticator, Microsoft
 * Authenticator, Authy etc. Aceita o código do intervalo anterior e do seguinte, para tolerar relógio
 * de celular um pouco adiantado ou atrasado.
 */
@Component
public class TotpService {

    static final String EMISSOR = "Hórus";
    private static final Pattern SEIS_DIGITOS = Pattern.compile("\\d{6}");

    private final SecretGenerator segredos = new DefaultSecretGenerator(32);
    private final CodeVerifier verificador;

    TotpService(Clock relogio) {
        DefaultCodeVerifier v = new DefaultCodeVerifier(
                new DefaultCodeGenerator(HashingAlgorithm.SHA1, 6),
                () -> relogio.instant().getEpochSecond());
        v.setTimePeriod(30);
        v.setAllowedTimePeriodDiscrepancy(1);
        this.verificador = v;
    }

    public String novoSegredo() {
        return segredos.generate();
    }

    /** QR Code em PNG, como data URI, para mostrar direto na tela sem gravar arquivo. */
    public String qrCode(String email, String segredo) {
        QrData dados = new QrData.Builder()
                .label(email)
                .secret(segredo)
                .issuer(EMISSOR)
                .algorithm(HashingAlgorithm.SHA1)
                .digits(6)
                .period(30)
                .build();
        try {
            ZxingPngQrGenerator gerador = new ZxingPngQrGenerator();
            gerador.setImageSize(240);
            return Utils.getDataUriForImage(gerador.generate(dados), gerador.getImageMimeType());
        } catch (QrGenerationException e) {
            throw new IllegalStateException("Não foi possível gerar o QR Code", e);
        }
    }

    public boolean confere(String segredo, String codigo) {
        if (segredo == null || codigo == null) {
            return false;
        }
        String limpo = codigo.replaceAll("\\s", "");
        return SEIS_DIGITOS.matcher(limpo).matches() && verificador.isValidCode(segredo, limpo);
    }
}
