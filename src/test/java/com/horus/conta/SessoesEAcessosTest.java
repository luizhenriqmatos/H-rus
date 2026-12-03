package com.horus.conta;

import static com.horus.support.Contas.SENHA;
import static com.horus.support.Navegador.destino;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.horus.identity.repository.UsuarioRepository;
import com.horus.identity.service.SessoesAbertas;
import com.horus.shared.cripto.Cifra;
import com.horus.support.BancoDeTeste;
import com.horus.support.Contas;
import com.horus.support.Navegador;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SessoesEAcessosTest extends BancoDeTeste {

    static final String CHROME_WINDOWS =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36";
    static final String SAFARI_IPHONE =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1";

    @Autowired
    MockMvc mvc;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    Cifra cifra;

    Navegador entrarCom(String email, String userAgent) throws Exception {
        Navegador nav = new Navegador(mvc);
        nav.abrir(post("/entrar")
                .with(csrf())
                .header("User-Agent", userAgent)
                .param("email", email)
                .param("senha", SENHA));
        var r = nav.abrir(post("/entrar/codigo")
                .with(csrf())
                .header("User-Agent", userAgent)
                .param("codigo", Contas.codigo(usuarios, cifra, email)));
        assertThat(destino(r)).isEqualTo("/");
        return nav;
    }

    @Test
    void listaMinhasSessoesEEncerraOutroAparelho() throws Exception {
        String email = "dono-" + UUID.randomUUID() + "@corais.com";
        Contas.donoLogado(mvc, usuarios, cifra, email);
        Navegador pc = entrarCom(email, CHROME_WINDOWS);
        Navegador celular = entrarCom(email, SAFARI_IPHONE);

        String html = pc.abrir(get("/conta/sessoes")).getResponse().getContentAsString();
        assertThat(html)
                .contains("Chrome no Windows")
                .contains("Safari no iPhone/iPad")
                .contains("Esta sessão");

        // Achar o id da sessão do celular no botão "Encerrar" da linha do Safari
        Matcher m = Pattern.compile("Safari no iPhone/iPad[\\s\\S]*?/conta/sessoes/([^/]+)/encerrar")
                .matcher(html);
        assertThat(m.find()).isTrue();
        pc.abrir(post("/conta/sessoes/" + m.group(1) + "/encerrar").with(csrf()));

        assertThat(destino(celular.abrir(get("/")))).isEqualTo("/entrar");
        assertThat(pc.abrir(get("/")).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void naoEncerraSessaoDeOutraPessoa() throws Exception {
        String a = "a-" + UUID.randomUUID() + "@a.com";
        String b = "b-" + UUID.randomUUID() + "@b.com";
        Navegador navA = Contas.donoLogado(mvc, usuarios, cifra, a);
        Contas.donoLogado(mvc, usuarios, cifra, b);
        Navegador navB = entrarCom(b, CHROME_WINDOWS);
        String htmlB = navB.abrir(get("/conta/sessoes")).getResponse().getContentAsString();
        assertThat(htmlB).doesNotContain(a);

        // A tenta encerrar uma sessão de B usando o cookie de B como id
        navA.abrir(
                post("/conta/sessoes/" + navB.cookie().getValue() + "/encerrar").with(csrf()));

        assertThat(navB.abrir(get("/")).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void historicoMostraErrosEAcertos() throws Exception {
        String email = "dono-" + UUID.randomUUID() + "@corais.com";
        Navegador eu = Contas.donoLogado(mvc, usuarios, cifra, email);
        new Navegador(mvc)
                .abrir(post("/entrar").with(csrf()).param("email", email).param("senha", "errada-errada"));
        entrarCom(email, CHROME_WINDOWS);

        String html = eu.abrir(get("/conta/acessos")).getResponse().getContentAsString();

        assertThat(html).contains("Senha errada").contains("Entrou (código do app)");
    }

    @Test
    void resumoDoNavegador() {
        assertThat(SessoesAbertas.resumirNavegador(CHROME_WINDOWS)).isEqualTo("Chrome no Windows");
        assertThat(SessoesAbertas.resumirNavegador(SAFARI_IPHONE)).isEqualTo("Safari no iPhone/iPad");
        assertThat(SessoesAbertas.resumirNavegador(null)).isEqualTo("Navegador desconhecido");
    }
}
