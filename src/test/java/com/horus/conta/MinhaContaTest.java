package com.horus.conta;

import static com.horus.support.Contas.SENHA;
import static com.horus.support.Navegador.destino;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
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
class MinhaContaTest extends BancoDeTeste {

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
        clearInvocations(emails);
    }

    /** Segundo navegador logado na mesma conta (senha + código do app). */
    Navegador outroAparelho(String emailLogin, String senha) throws Exception {
        Navegador nav = new Navegador(mvc);
        var r = nav.abrir(
                post("/entrar").with(csrf()).param("email", emailLogin).param("senha", senha));
        assertThat(destino(r)).isEqualTo("/entrar/codigo");
        r = nav.abrir(post("/entrar/codigo").with(csrf()).param("codigo", Contas.codigo(usuarios, cifra, emailLogin)));
        assertThat(destino(r)).isEqualTo("/");
        return nav;
    }

    @Test
    void telaMostraNomeEEmail() throws Exception {
        String html = eu.abrir(get("/conta")).getResponse().getContentAsString();

        assertThat(html).contains("Minha conta").contains(email).contains("Ativa");
    }

    @Test
    void trocarNomeAtualizaATelaEOMenu() throws Exception {
        eu.abrir(post("/conta/perfil").with(csrf()).param("nome", "Luiz Henrique"));

        String html = eu.abrir(get("/")).getResponse().getContentAsString();
        assertThat(html).contains("Luiz Henrique");
    }

    @Test
    void senhaAtualErradaNaoTrocaNada() throws Exception {
        var r = eu.abrir(post("/conta/senha")
                .with(csrf())
                .param("senhaAtual", "errada-errada")
                .param("senhaNova", "nova-senha-789"));

        assertThat(r.getResponse().getContentAsString()).contains("Senha atual incorreta");
        outroAparelho(email, SENHA); // a senha antiga continua valendo
    }

    @Test
    void trocarSenhaESairDosOutrosDerrubaSoOsOutrosAparelhos() throws Exception {
        Navegador celular = outroAparelho(email, SENHA);

        var r = eu.abrir(post("/conta/senha")
                .with(csrf())
                .param("senhaAtual", SENHA)
                .param("senhaNova", "nova-senha-789")
                .param("sairDosOutros", "true"));

        assertThat(destino(r)).isEqualTo("/conta");
        assertThat(eu.abrir(get("/")).getResponse().getStatus()).isEqualTo(200);
        assertThat(destino(celular.abrir(get("/")))).isEqualTo("/entrar");
        outroAparelho(email, "nova-senha-789");
    }

    String linkDeEmail() {
        ArgumentCaptor<Mensagem> captor = ArgumentCaptor.forClass(Mensagem.class);
        verify(emails, atLeastOnce()).enviar(captor.capture());
        Matcher m = Pattern.compile("/conta/email/confirmar\\?token=([A-Za-z0-9_-]+)")
                .matcher(captor.getValue().texto());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void emailSoMudaDepoisDoLinkEOAntigoRecebeAviso() throws Exception {
        String novo = "novo-" + UUID.randomUUID() + "@corais.com";
        eu.abrir(post("/conta/email").with(csrf()).param("emailNovo", novo).param("senhaAtual", SENHA));
        String token = linkDeEmail();
        assertThat(TenantContext.comoSistema(() -> usuarios.findByEmail(email))).isPresent();
        clearInvocations(emails);

        var r = new Navegador(mvc).abrir(get("/conta/email/confirmar").param("token", token));

        assertThat(destino(r)).isEqualTo("/entrar?email");
        assertThat(TenantContext.comoSistema(() -> usuarios.findByEmail(novo))).isPresent();
        ArgumentCaptor<Mensagem> aviso = ArgumentCaptor.forClass(Mensagem.class);
        verify(emails).enviar(aviso.capture());
        assertThat(aviso.getValue().para()).isEqualTo(email);
        assertThat(destino(eu.abrir(get("/")))).isEqualTo("/entrar");
        // Link não vale de novo
        assertThat(new Navegador(mvc)
                        .abrir(get("/conta/email/confirmar").param("token", token))
                        .getResponse()
                        .getContentAsString())
                .contains("Link inválido");
    }

    @Test
    void naoTrocaParaEmailDeOutraConta() throws Exception {
        String outro = "outro-" + UUID.randomUUID() + "@x.com";
        Contas.donoLogado(mvc, usuarios, cifra, outro);
        clearInvocations(emails);

        var r = eu.abrir(
                post("/conta/email").with(csrf()).param("emailNovo", outro).param("senhaAtual", SENHA));

        assertThat(r.getResponse().getContentAsString()).contains("já tem uma conta");
    }
}
