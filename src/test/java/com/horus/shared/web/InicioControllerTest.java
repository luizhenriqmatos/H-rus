package com.horus.shared.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(InicioController.class)
@WithMockUser
class InicioControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void paginaInicialUsaOLayoutDoPainel() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("inicio"))
                .andExpect(content().string(containsString("<title>Início · Hórus, o Sentinela</title>")))
                .andExpect(content().string(containsString("/css/tokens-")))
                .andExpect(content().string(containsString("aria-label=\"Navegação principal\"")));
    }
}
