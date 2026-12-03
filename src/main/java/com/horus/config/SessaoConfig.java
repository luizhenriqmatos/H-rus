package com.horus.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Cookie da sessão (Spring Session JDBC). Definido aqui de forma explícita: as propriedades
 * {@code server.servlet.session.cookie.*} não chegam ao Spring Session nesta versão, e o padrão dele
 * sai sem HttpOnly e sem Secure. O teste CadastroELoginTest confere isso.
 */
@Configuration
class SessaoConfig {

    static final String NOME_COOKIE = "HORUS_SESSAO";

    @Bean
    CookieSerializer cookieDaSessao(@Value("${horus.sessao.cookie-seguro:true}") boolean seguro) {
        DefaultCookieSerializer cookie = new DefaultCookieSerializer();
        cookie.setCookieName(NOME_COOKIE);
        cookie.setUseHttpOnlyCookie(true);
        cookie.setUseSecureCookie(seguro);
        cookie.setSameSite("Lax");
        cookie.setCookiePath("/");
        return cookie;
    }
}
