package com.horus.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.horus.identity.domain.Papel;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.tenant.TenantContext;
import com.horus.support.BancoDeTeste;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class CadastroELoginTest extends BancoDeTeste {

    static final String SENHA = "senha-forte-123";

    @Autowired
    MockMvc mvc;

    @Autowired
    UsuarioRepository usuarios;

    String emailNovo() {
        return "dono-" + UUID.randomUUID() + "@pousada.com";
    }

    MockHttpServletRequestBuilder cadastro(String email, String senha) {
        return post("/cadastro")
                .with(csrf())
                .param("nomeEmpresa", "Pousada Vila dos Corais")
                .param("nome", "Luiz")
                .param("email", email)
                .param("senha", senha);
    }

    /** Sessão no banco (Spring Session): confere o cookie e que ele já abre a próxima tela. */
    void conferirCookie(MvcResult resultado) throws Exception {
        Cookie sessao = resultado.getResponse().getCookie("HORUS_SESSAO");
        assertThat(sessao).as("cookie de sessão").isNotNull();
        assertThat(sessao.isHttpOnly()).isTrue();
        assertThat(sessao.getSecure()).isTrue();
        assertThat(sessao.getAttribute("SameSite")).isEqualTo("Lax");
        mvc.perform(get("/2fa/configurar").cookie(sessao))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Proteja sua conta")));
    }

    @Test
    void anonimoVaiParaATelaDeEntrar() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/entrar"));
    }

    @Test
    void telasPublicasAbremSemLogin() throws Exception {
        mvc.perform(get("/entrar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Entrar")));
        mvc.perform(get("/cadastro"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Criar conta")));
    }

    @Test
    void cadastroCriaEmpresaEDonoJaLogado() throws Exception {
        String email = emailNovo();

        var resultado = mvc.perform(cadastro(email, SENHA))
                .andExpect(redirectedUrl("/2fa/configurar"))
                .andReturn();
        conferirCookie(resultado);

        var dono = TenantContext.comoSistema(() -> usuarios.findByEmail(email)).orElseThrow();
        assertThat(dono.getPapel()).isEqualTo(Papel.DONO);
        assertThat(dono.getSenhaHash()).startsWith("$2a$12$");
    }

    @Test
    void cadastroRecusaEmailRepetido() throws Exception {
        String email = emailNovo();
        mvc.perform(cadastro(email, SENHA));

        mvc.perform(cadastro(email.toUpperCase(), SENHA))
                .andExpect(status().isOk())
                .andExpect(unauthenticated())
                .andExpect(content().string(containsString("Já existe uma conta com este e-mail")));
    }

    @Test
    void cadastroRecusaSenhaCurta() throws Exception {
        mvc.perform(cadastro(emailNovo(), "curta"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("pelo menos 10 caracteres")));
    }

    @Test
    void cadastroRecusaSenhaIgualAoEmail() throws Exception {
        String email = "abcdefghij@x.com";
        mvc.perform(cadastro(email, email))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("não pode ser igual ao e-mail")));
    }

    @Test
    void postSemTokenCsrfEhRecusado() throws Exception {
        mvc.perform(post("/cadastro").param("email", emailNovo())).andExpect(status().isForbidden());
    }

    @Test
    void loginDeDonoSem2faLevaParaConfigurar() throws Exception {
        String email = emailNovo();
        mvc.perform(cadastro(email, SENHA));

        var resultado = mvc.perform(
                        post("/entrar").with(csrf()).param("email", email).param("senha", SENHA))
                .andExpect(redirectedUrl("/2fa/configurar"))
                .andReturn();
        conferirCookie(resultado);
    }

    @Test
    void loginComSenhaErradaVoltaComMensagemGenerica() throws Exception {
        String email = emailNovo();
        mvc.perform(cadastro(email, SENHA));

        mvc.perform(post("/entrar").with(csrf()).param("email", email).param("senha", "errada-errada"))
                .andExpect(redirectedUrl("/entrar?erro"))
                .andExpect(unauthenticated());
        mvc.perform(get("/entrar").param("erro", ""))
                .andExpect(content().string(containsString("E-mail ou senha incorretos")));
    }

    @Test
    void sairEncerraASessao() throws Exception {
        mvc.perform(post("/sair").with(csrf())).andExpect(redirectedUrl("/entrar?saiu"));
    }
}
