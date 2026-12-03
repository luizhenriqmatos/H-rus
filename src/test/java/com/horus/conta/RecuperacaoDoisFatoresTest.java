package com.horus.conta;

import static com.horus.support.Contas.SENHA;
import static com.horus.support.Navegador.destino;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.cripto.Cifra;
import com.horus.shared.email.EnviadorEmail;
import com.horus.shared.email.Mensagem;
import com.horus.shared.tenant.TenantContext;
import com.horus.support.BancoDeTeste;
import com.horus.support.Contas;
import com.horus.support.Navegador;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RecuperacaoDoisFatoresTest extends BancoDeTeste {

    @Autowired
    MockMvc mvc;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    Cifra cifra;

    @MockitoBean
    EnviadorEmail emails;

    String email = "dono-" + UUID.randomUUID() + "@corais.com";
    Navegador eu;

    @BeforeEach
    void entrar() throws Exception {
        eu = Contas.donoLogado(mvc, usuarios, cifra, email);
    }

    List<String> gerarCodigos(Navegador nav, String emailDaConta) throws Exception {
        String html = nav.abrir(post("/conta/2fa/codigos")
                        .with(csrf())
                        .param("codigo", Contas.codigo(usuarios, cifra, emailDaConta)))
                .getResponse()
                .getContentAsString();
        Matcher m = Pattern.compile(">([A-Z2-9]{4}-[A-Z2-9]{4})<").matcher(html);
        List<String> codigos = new ArrayList<>();
        while (m.find()) {
            codigos.add(m.group(1));
        }
        return codigos;
    }

    String entrarComCodigo(String emailDaConta, String codigo) throws Exception {
        Navegador nav = new Navegador(mvc);
        nav.abrir(post("/entrar").with(csrf()).param("email", emailDaConta).param("senha", SENHA));
        return destino(nav.abrir(post("/entrar/codigo").with(csrf()).param("codigo", codigo)));
    }

    @Test
    void geraDezCodigosEMostraUmaVez() throws Exception {
        List<String> codigos = gerarCodigos(eu, email);

        assertThat(codigos).hasSize(10).doesNotHaveDuplicates();
        assertThat(eu.abrir(get("/conta")).getResponse().getContentAsString())
                .doesNotContain(codigos.get(0))
                .contains(">10</strong> de 10");
    }

    @Test
    void codigoDoAppErradoNaoGera() throws Exception {
        String html = eu.abrir(post("/conta/2fa/codigos").with(csrf()).param("codigo", "000000"))
                .getResponse()
                .getContentAsString();

        assertThat(html).contains("Código do app não confere");
    }

    @Test
    void codigoDeRecuperacaoEntraUmaUnicaVez() throws Exception {
        String codigo = gerarCodigos(eu, email).get(3);

        assertThat(entrarComCodigo(email, codigo.toLowerCase())).isEqualTo("/conta");
        assertThat(entrarComCodigo(email, codigo)).isNotEqualTo("/conta");
    }

    @Test
    void gerarDeNovoInvalidaOsAntigos() throws Exception {
        String antigo = gerarCodigos(eu, email).get(0);
        gerarCodigos(eu, email);

        assertThat(entrarComCodigo(email, antigo)).isNotEqualTo("/conta");
    }

    @Test
    void trocarDeCelularPedeQrCodeNovo() throws Exception {
        String segredoAntigo = TenantContext.comoSistema(() -> usuarios.findByEmail(email))
                .orElseThrow()
                .getTotpSegredoCifrado();

        var r = eu.abrir(post("/conta/2fa/trocar").with(csrf()).param("codigo", Contas.codigo(usuarios, cifra, email)));

        assertThat(destino(r)).isEqualTo("/2fa/configurar");
        assertThat(destino(eu.abrir(get("/")))).isEqualTo("/2fa/configurar");
        eu.abrir(get("/2fa/configurar"));
        var u = TenantContext.comoSistema(() -> usuarios.findByEmail(email)).orElseThrow();
        assertThat(u.isTotpAtivo()).isFalse();
        assertThat(u.getTotpSegredoCifrado()).isNotEqualTo(segredoAntigo);
        r = eu.abrir(post("/2fa/configurar").with(csrf()).param("codigo", Contas.codigo(usuarios, cifra, email)));
        assertThat(destino(r)).isEqualTo("/?2fa=ativado");
    }

    /** Operador convidado, com 2FA configurado. */
    String operadorComDoisFatores() throws Exception {
        String op = "op-" + UUID.randomUUID() + "@corais.com";
        eu.abrir(post("/usuarios/convites").with(csrf()).param("email", op).param("papel", "OPERADOR"));
        ArgumentCaptor<Mensagem> captor = ArgumentCaptor.forClass(Mensagem.class);
        verify(emails, atLeastOnce()).enviar(captor.capture());
        Matcher m = Pattern.compile("token=([A-Za-z0-9_-]+)")
                .matcher(captor.getValue().texto());
        assertThat(m.find()).isTrue();
        Navegador nav = new Navegador(mvc);
        nav.abrir(post("/convite")
                .with(csrf())
                .param("token", m.group(1))
                .param("nome", "Otto")
                .param("senha", SENHA));
        nav.abrir(post("/entrar").with(csrf()).param("email", op).param("senha", SENHA));
        nav.abrir(get("/2fa/configurar"));
        nav.abrir(post("/2fa/configurar").with(csrf()).param("codigo", Contas.codigo(usuarios, cifra, op)));
        return op;
    }

    @Test
    void donoRedefineO2faDeOutraPessoa() throws Exception {
        String op = operadorComDoisFatores();
        UUID id = TenantContext.comoSistema(() -> usuarios.findByEmail(op))
                .orElseThrow()
                .getId();

        var r = eu.abrir(post("/usuarios/" + id + "/redefinir-2fa").with(csrf()));

        assertThat(destino(r)).isEqualTo("/usuarios");
        assertThat(TenantContext.comoSistema(() -> usuarios.findById(id))
                        .orElseThrow()
                        .isTotpAtivo())
                .isFalse();
        var login = new Navegador(mvc)
                .abrir(post("/entrar").with(csrf()).param("email", op).param("senha", SENHA));
        assertThat(destino(login)).isEqualTo("/2fa/configurar");
    }

    @Test
    void outraEmpresaNaoRedefine() throws Exception {
        UUID meuId = TenantContext.comoSistema(() -> usuarios.findByEmail(email))
                .orElseThrow()
                .getId();
        Navegador outro = Contas.donoLogado(mvc, usuarios, cifra, "outro-" + UUID.randomUUID() + "@x.com");

        assertThat(outro.abrir(post("/usuarios/" + meuId + "/redefinir-2fa").with(csrf()))
                        .getResponse()
                        .getStatus())
                .isEqualTo(404);
    }
}
