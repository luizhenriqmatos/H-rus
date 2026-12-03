package com.horus.identity.web;

import static com.horus.support.Navegador.destino;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.horus.identity.domain.TentativaLogin;
import com.horus.identity.repository.TentativaLoginRepository;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.identity.service.TentativasLogin;
import com.horus.shared.tenant.TenantContext;
import com.horus.support.BancoDeTeste;
import com.horus.support.Navegador;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class BloqueioEAuditoriaTest extends BancoDeTeste {

    static final String SENHA = "senha-forte-123";

    @Autowired
    MockMvc mvc;

    @Autowired
    TentativaLoginRepository tentativas;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    org.springframework.security.crypto.password.PasswordEncoder codificador;

    String email = "dono-" + UUID.randomUUID() + "@corais.com";

    @BeforeEach
    void dono() throws Exception {
        mvc.perform(post("/cadastro")
                .with(csrf())
                .param("nomeEmpresa", "Mercado Bom Preço")
                .param("nome", "Bia")
                .param("email", email)
                .param("senha", SENHA));
    }

    MockHttpServletRequestBuilder entrar(String senha, String ip) {
        return post("/entrar")
                .with(csrf())
                .with(r -> {
                    r.setRemoteAddr(ip);
                    return r;
                })
                .param("email", email)
                .param("senha", senha);
    }

    void errarCincoVezes(String ip) throws Exception {
        for (int i = 0; i < TentativasLogin.MAXIMO_FALHAS; i++) {
            mvc.perform(entrar("senha-errada-" + i, ip));
        }
    }

    @Test
    void cincoErrosBloqueiamAteASenhaCerta() throws Exception {
        errarCincoVezes("203.0.113.7");

        var r = new Navegador(mvc).abrir(entrar(SENHA, "203.0.113.7"));

        assertThat(destino(r)).isEqualTo("/entrar?erro");
        assertThat(r.getResponse().getCookie(Navegador.COOKIE)).isNull();
    }

    @Test
    void bloqueioEhPorEmailEIp() throws Exception {
        errarCincoVezes("203.0.113.7");

        var r = new Navegador(mvc).abrir(entrar(SENHA, "198.51.100.20"));

        assertThat(destino(r)).isEqualTo("/2fa/configurar");
    }

    @Test
    void quatroErrosAindaDeixamEntrar() throws Exception {
        for (int i = 0; i < TentativasLogin.MAXIMO_FALHAS - 1; i++) {
            mvc.perform(entrar("errada-" + i, "203.0.113.8"));
        }

        assertThat(destino(new Navegador(mvc).abrir(entrar(SENHA, "203.0.113.8"))))
                .isEqualTo("/2fa/configurar");
    }

    @Test
    void auditoriaRegistraCadaTentativaComIpEMotivo() throws Exception {
        mvc.perform(entrar("errada", "203.0.113.9"));
        mvc.perform(entrar(SENHA, "203.0.113.9"));

        var registros = tentativas.findByEmailOrderByEmDesc(email);

        assertThat(registros).hasSize(2);
        assertThat(registros).extracting(TentativaLogin::getMotivo).containsExactly("SENHA_OK", "SENHA_ERRADA");
        assertThat(registros).allMatch(t -> t.getIp().equals("203.0.113.9"));
        assertThat(registros.get(0).getEmpresaId()).isNotNull();
        assertThat(registros.get(0).isSucesso()).isTrue();
    }

    @Test
    void emailInexistenteTambemEhRegistradoEBloqueado() throws Exception {
        String fantasma = "ninguem-" + UUID.randomUUID() + "@x.com";
        for (int i = 0; i < TentativasLogin.MAXIMO_FALHAS + 1; i++) {
            mvc.perform(post("/entrar").with(csrf()).param("email", fantasma).param("senha", "qualquer-coisa"));
        }

        assertThat(tentativas.findByEmailOrderByEmDesc(fantasma))
                .extracting(TentativaLogin::getMotivo)
                .first()
                .isEqualTo("BLOQUEADO");
    }

    @Test
    void loginCompletoGravaUltimoAcesso() throws Exception {
        var dono = TenantContext.comoSistema(() -> usuarios.findByEmail(email)).orElseThrow();
        String emailCliente = "cliente-" + UUID.randomUUID() + "@x.com";
        TenantContext.executarComo(dono.getEmpresaId(), () -> {
            var cliente = new com.horus.identity.domain.Usuario(
                    "Cliente", emailCliente, com.horus.identity.domain.Papel.CLIENTE);
            cliente.definirSenha(codificador.encode(SENHA));
            return usuarios.save(cliente);
        });

        mvc.perform(post("/entrar").with(csrf()).param("email", emailCliente).param("senha", SENHA));

        var cliente = TenantContext.comoSistema(() -> usuarios.findByEmail(emailCliente))
                .orElseThrow();
        assertThat(cliente.getUltimoLoginEm()).isNotNull();
    }
}
