package com.horus.support;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Simula um navegador sobre o MockMvc: guarda o cookie de sessão e o reenvia, como faria o Chrome. As
 * sessões ficam no banco (Spring Session), então seguir o cookie é a forma fiel de testar o login.
 */
public class Navegador {

    public static final String COOKIE = "HORUS_SESSAO";

    private final MockMvc mvc;
    private Cookie sessao;

    public Navegador(MockMvc mvc) {
        this.mvc = mvc;
    }

    public MvcResult abrir(MockHttpServletRequestBuilder requisicao) throws Exception {
        if (sessao != null) {
            requisicao.cookie(sessao);
        }
        MvcResult resultado = mvc.perform(requisicao).andReturn();
        Cookie novo = resultado.getResponse().getCookie(COOKIE);
        if (novo != null) {
            sessao = novo.getMaxAge() == 0 ? null : novo;
        }
        return resultado;
    }

    public Cookie cookie() {
        assertThat(sessao).as("cookie de sessão").isNotNull();
        return sessao;
    }

    /** Destino do redirecionamento (Location) ou null. */
    public static String destino(MvcResult resultado) {
        return resultado.getResponse().getRedirectedUrl();
    }
}
