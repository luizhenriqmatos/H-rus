package com.horus.identity.web;

import static com.horus.support.Navegador.destino;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.horus.identity.domain.Papel;
import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.cripto.Cifra;
import com.horus.shared.tenant.TenantContext;
import com.horus.support.BancoDeTeste;
import com.horus.support.Navegador;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DoisFatoresTest extends BancoDeTeste {

    static final String SENHA = "senha-forte-123";

    @Autowired
    MockMvc mvc;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    Cifra cifra;

    @Autowired
    PasswordEncoder codificador;

    String email = "dono-" + UUID.randomUUID() + "@corais.com";

    Navegador cadastrarDono() throws Exception {
        Navegador nav = new Navegador(mvc);
        var r = nav.abrir(post("/cadastro")
                .with(csrf())
                .param("nomeEmpresa", "Pousada Vila dos Corais")
                .param("nome", "Luiz")
                .param("email", email)
                .param("senha", SENHA));
        assertThat(destino(r)).isEqualTo("/2fa/configurar");
        return nav;
    }

    String codigoAtual() throws Exception {
        Usuario u = TenantContext.comoSistema(() -> usuarios.findByEmail(email)).orElseThrow();
        String segredo = cifra.decifrar(u.getTotpSegredoCifrado());
        long intervalo = Instant.now().getEpochSecond() / 30;
        return new DefaultCodeGenerator().generate(segredo, intervalo);
    }

    Navegador donoCom2faAtivo() throws Exception {
        Navegador nav = cadastrarDono();
        nav.abrir(get("/2fa/configurar"));
        var r = nav.abrir(post("/2fa/configurar").with(csrf()).param("codigo", codigoAtual()));
        assertThat(destino(r)).isEqualTo("/?2fa=ativado");
        return nav;
    }

    @Test
    void donoNovoNaoAbreOPainelSemConfigurar2fa() throws Exception {
        Navegador nav = cadastrarDono();

        assertThat(destino(nav.abrir(get("/")))).isEqualTo("/2fa/configurar");
    }

    @Test
    void telaDeConfigurarMostraQrCodeESegredoFicaCifradoNoBanco() throws Exception {
        Navegador nav = cadastrarDono();

        var r = nav.abrir(get("/2fa/configurar"));

        assertThat(r.getResponse().getContentAsString()).contains("data:image/png;base64,");
        Usuario u = TenantContext.comoSistema(() -> usuarios.findByEmail(email)).orElseThrow();
        assertThat(u.isTotpAtivo()).isFalse();
        assertThat(u.getTotpSegredoCifrado()).isNotBlank();
        // O texto no banco não é o segredo em claro (Base32 tem só A-Z e 2-7)
        assertThat(u.getTotpSegredoCifrado()).isNotEqualTo(cifra.decifrar(u.getTotpSegredoCifrado()));
    }

    @Test
    void recarregarATelaNaoTrocaOSegredo() throws Exception {
        Navegador nav = cadastrarDono();
        nav.abrir(get("/2fa/configurar"));
        String primeiro = codigoAtual();

        nav.abrir(get("/2fa/configurar"));

        assertThat(codigoAtual()).isEqualTo(primeiro);
    }

    @Test
    void codigoErradoNaConfiguracaoNaoAtiva() throws Exception {
        Navegador nav = cadastrarDono();
        nav.abrir(get("/2fa/configurar"));

        var r = nav.abrir(post("/2fa/configurar").with(csrf()).param("codigo", "000000"));

        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        assertThat(r.getResponse().getContentAsString()).contains("Código não confere");
        assertThat(destino(nav.abrir(get("/")))).isEqualTo("/2fa/configurar");
    }

    @Test
    void codigoCertoAtivaELiberaOPainel() throws Exception {
        Navegador nav = donoCom2faAtivo();

        var painel = nav.abrir(get("/"));

        assertThat(painel.getResponse().getStatus()).isEqualTo(200);
        assertThat(TenantContext.comoSistema(() -> usuarios.findByEmail(email))
                        .orElseThrow()
                        .isTotpAtivo())
                .isTrue();
    }

    @Test
    void loginComDoisFatoresPedeOCodigoAntesDoPainel() throws Exception {
        donoCom2faAtivo();
        Navegador nav = new Navegador(mvc);

        var r = nav.abrir(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA));
        assertThat(destino(r)).isEqualTo("/entrar/codigo");
        assertThat(destino(nav.abrir(get("/")))).isEqualTo("/entrar/codigo");

        r = nav.abrir(post("/entrar/codigo").with(csrf()).param("codigo", codigoAtual()));
        assertThat(destino(r)).isEqualTo("/");
        assertThat(nav.abrir(get("/")).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void cincoCodigosErradosEncerramASessao() throws Exception {
        donoCom2faAtivo();
        Navegador nav = new Navegador(mvc);
        nav.abrir(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA));

        for (int i = 1; i < DoisFatoresController.MAXIMO_ERROS_CODIGO; i++) {
            var r = nav.abrir(post("/entrar/codigo").with(csrf()).param("codigo", "000000"));
            assertThat(r.getResponse().getContentAsString()).contains("Código não confere");
        }
        var ultima = nav.abrir(post("/entrar/codigo").with(csrf()).param("codigo", "000000"));

        assertThat(destino(ultima)).isEqualTo("/entrar?erro");
        assertThat(destino(nav.abrir(get("/")))).isEqualTo("/entrar");
    }

    @Test
    void clienteSem2faEntraDireto() throws Exception {
        donoCom2faAtivo();
        UUID empresa = TenantContext.comoSistema(() -> usuarios.findByEmail(email))
                .orElseThrow()
                .getEmpresaId();
        String emailCliente = "cliente-" + UUID.randomUUID() + "@corais.com";
        TenantContext.executarComo(empresa, () -> {
            Usuario cliente = new Usuario("Cliente", emailCliente, Papel.CLIENTE);
            cliente.definirSenha(codificador.encode(SENHA));
            return usuarios.save(cliente);
        });
        Navegador nav = new Navegador(mvc);

        var r = nav.abrir(
                post("/entrar").with(csrf()).param("email", emailCliente).param("senha", SENHA));

        assertThat(destino(r)).isEqualTo("/");
        assertThat(nav.abrir(get("/")).getResponse().getStatus()).isEqualTo(200);
    }
}
