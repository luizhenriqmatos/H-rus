package com.horus.identity.web;

import static com.horus.support.Contas.SENHA;
import static com.horus.support.Navegador.destino;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.horus.identity.domain.Papel;
import com.horus.identity.domain.Usuario;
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
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class EquipeTest extends BancoDeTeste {

    @Autowired
    MockMvc mvc;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    Cifra cifra;

    @MockitoBean
    EnviadorEmail emails;

    String emailDono = "dono-" + UUID.randomUUID() + "@corais.com";
    Navegador dono;

    @BeforeEach
    void entrar() throws Exception {
        dono = Contas.donoLogado(mvc, usuarios, cifra, emailDono);
        clearInvocations(emails);
    }

    String convidar(String email, Papel papel) throws Exception {
        var r = dono.abrir(
                post("/usuarios/convites").with(csrf()).param("email", email).param("papel", papel.name()));
        assertThat(destino(r)).isEqualTo("/usuarios");
        ArgumentCaptor<Mensagem> captor = ArgumentCaptor.forClass(Mensagem.class);
        verify(emails, atLeastOnce()).enviar(captor.capture());
        Mensagem m = captor.getValue();
        assertThat(m.para()).isEqualTo(email);
        Matcher achado = Pattern.compile("/convite\\?token=([A-Za-z0-9_-]+)").matcher(m.texto());
        assertThat(achado.find()).isTrue();
        clearInvocations(emails);
        return achado.group(1);
    }

    @Test
    void conviteCompleto_clienteDefineNomeESenhaEEntra() throws Exception {
        String email = "cliente-" + UUID.randomUUID() + "@x.com";
        String token = convidar(email, Papel.CLIENTE);

        var lista = dono.abrir(get("/usuarios")).getResponse().getContentAsString();
        assertThat(lista).contains(email).contains("Convite pendente");

        Navegador convidado = new Navegador(mvc);
        assertThat(convidado
                        .abrir(get("/convite").param("token", token))
                        .getResponse()
                        .getContentAsString())
                .contains("Criar seu acesso")
                .contains(email);
        var r = convidado.abrir(post("/convite")
                .with(csrf())
                .param("token", token)
                .param("nome", "Carla")
                .param("senha", SENHA));
        assertThat(destino(r)).isEqualTo("/entrar?convite");

        r = convidado.abrir(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA));
        assertThat(destino(r)).isEqualTo("/");
        Usuario carla =
                TenantContext.comoSistema(() -> usuarios.findByEmail(email)).orElseThrow();
        assertThat(carla.getNome()).isEqualTo("Carla");
        assertThat(carla.getPapel()).isEqualTo(Papel.CLIENTE);
    }

    @Test
    void linkDeConviteSoFuncionaUmaVez() throws Exception {
        String email = "op-" + UUID.randomUUID() + "@x.com";
        String token = convidar(email, Papel.OPERADOR);
        Navegador convidado = new Navegador(mvc);
        convidado.abrir(post("/convite")
                .with(csrf())
                .param("token", token)
                .param("nome", "Otto")
                .param("senha", SENHA));

        var segunda = convidado.abrir(get("/convite").param("token", token));

        assertThat(segunda.getResponse().getContentAsString()).contains("Link inválido");
    }

    @Test
    void tokenInventadoMostraLinkInvalido() throws Exception {
        var r = new Navegador(mvc).abrir(get("/convite").param("token", "inventado"));

        assertThat(r.getResponse().getContentAsString()).contains("Link inválido");
    }

    @Test
    void reenviarConviteInvalidaOLinkAnterior() throws Exception {
        String email = "op-" + UUID.randomUUID() + "@x.com";
        String primeiro = convidar(email, Papel.OPERADOR);
        String segundo = convidar(email, Papel.OPERADOR);

        Navegador nav = new Navegador(mvc);
        assertThat(nav.abrir(get("/convite").param("token", primeiro))
                        .getResponse()
                        .getContentAsString())
                .contains("Link inválido");
        assertThat(nav.abrir(get("/convite").param("token", segundo))
                        .getResponse()
                        .getContentAsString())
                .contains("Criar seu acesso");
    }

    @Test
    void naoConvidaEmailQueJaTemConta() throws Exception {
        var r = dono.abrir(post("/usuarios/convites")
                .with(csrf())
                .param("email", emailDono)
                .param("papel", "OPERADOR"));

        assertThat(r.getResponse().getContentAsString()).contains("já tem uma conta");
        verify(emails, never()).enviar(Mockito.any());
    }

    @Test
    void desativarDerrubaASessaoAberta() throws Exception {
        String email = "cliente-" + UUID.randomUUID() + "@x.com";
        String token = convidar(email, Papel.CLIENTE);
        Navegador cliente = new Navegador(mvc);
        cliente.abrir(post("/convite")
                .with(csrf())
                .param("token", token)
                .param("nome", "Cid")
                .param("senha", SENHA));
        cliente.abrir(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA));
        assertThat(cliente.abrir(get("/")).getResponse().getStatus()).isEqualTo(200);
        UUID id = TenantContext.comoSistema(() -> usuarios.findByEmail(email))
                .orElseThrow()
                .getId();

        var r = dono.abrir(post("/usuarios/" + id + "/desativar").with(csrf()));
        assertThat(destino(r)).isEqualTo("/usuarios");

        // Mesma sessão do cliente agora volta para a tela de entrar
        assertThat(destino(cliente.abrir(get("/")))).isEqualTo("/entrar");
        // E não consegue entrar de novo
        var login = new Navegador(mvc)
                .abrir(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA));
        assertThat(destino(login)).isEqualTo("/entrar?erro");
    }

    @Test
    void donoDeOutraEmpresaRecebe404AoDesativar() throws Exception {
        UUID meuId = TenantContext.comoSistema(() -> usuarios.findByEmail(emailDono))
                .orElseThrow()
                .getId();
        Navegador outro = Contas.donoLogado(mvc, usuarios, cifra, "outro-" + UUID.randomUUID() + "@b.com");

        var r = outro.abrir(post("/usuarios/" + meuId + "/desativar").with(csrf()));

        assertThat(r.getResponse().getStatus()).isEqualTo(404);
        assertThat(TenantContext.comoSistema(() -> usuarios.findById(meuId))
                        .orElseThrow()
                        .isAtivo())
                .isTrue();
    }

    @Test
    void outraEmpresaNaoApareceNaLista() throws Exception {
        String outroEmail = "outro-" + UUID.randomUUID() + "@b.com";
        Contas.donoLogado(mvc, usuarios, cifra, outroEmail);

        assertThat(dono.abrir(get("/usuarios")).getResponse().getContentAsString())
                .doesNotContain(outroEmail);
    }

    @Test
    void clienteNaoAbreAGestaoDeUsuarios() throws Exception {
        String email = "cliente-" + UUID.randomUUID() + "@x.com";
        String token = convidar(email, Papel.CLIENTE);
        Navegador cliente = new Navegador(mvc);
        cliente.abrir(post("/convite")
                .with(csrf())
                .param("token", token)
                .param("nome", "Cid")
                .param("senha", SENHA));
        cliente.abrir(post("/entrar").with(csrf()).param("email", email).param("senha", SENHA));

        assertThat(cliente.abrir(get("/usuarios")).getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void naoDesativaAPropriaConta() throws Exception {
        UUID meuId = TenantContext.comoSistema(() -> usuarios.findByEmail(emailDono))
                .orElseThrow()
                .getId();

        dono.abrir(post("/usuarios/" + meuId + "/desativar").with(csrf()));

        assertThat(TenantContext.comoSistema(() -> usuarios.findById(meuId))
                        .orElseThrow()
                        .isAtivo())
                .isTrue();
    }

    // ---- Recuperação de senha ----

    String pedirLinkDeSenha(String email) throws Exception {
        var r = new Navegador(mvc).abrir(post("/senha/esqueci").with(csrf()).param("email", email));
        assertThat(destino(r)).isEqualTo("/senha/esqueci?enviado");
        ArgumentCaptor<Mensagem> captor = ArgumentCaptor.forClass(Mensagem.class);
        verify(emails, atLeastOnce()).enviar(captor.capture());
        Matcher achado = Pattern.compile("/senha/nova\\?token=([A-Za-z0-9_-]+)")
                .matcher(captor.getValue().texto());
        assertThat(achado.find()).isTrue();
        clearInvocations(emails);
        return achado.group(1);
    }

    @Test
    void esqueciASenhaRespondeIgualParaEmailInexistenteENaoEnvia() throws Exception {
        var r = new Navegador(mvc).abrir(post("/senha/esqueci").with(csrf()).param("email", "ninguem@x.com"));

        assertThat(destino(r)).isEqualTo("/senha/esqueci?enviado");
        verify(emails, never()).enviar(Mockito.any());
    }

    @Test
    void redefinirSenhaTrocaASenhaEDerrubaSessoes() throws Exception {
        String token = pedirLinkDeSenha(emailDono);
        Navegador outro = new Navegador(mvc);
        assertThat(outro.abrir(get("/senha/nova").param("token", token))
                        .getResponse()
                        .getContentAsString())
                .contains("Nova senha");

        var r = outro.abrir(
                post("/senha/nova").with(csrf()).param("token", token).param("senha", "outra-senha-456"));
        assertThat(destino(r)).isEqualTo("/entrar?senha");

        // Sessão antiga do dono caiu
        assertThat(destino(dono.abrir(get("/")))).isEqualTo("/entrar");
        // Senha antiga não entra; a nova leva ao código do 2FA
        assertThat(destino(new Navegador(mvc)
                        .abrir(post("/entrar")
                                .with(csrf())
                                .param("email", emailDono)
                                .param("senha", SENHA))))
                .isEqualTo("/entrar?erro");
        assertThat(destino(new Navegador(mvc)
                        .abrir(post("/entrar")
                                .with(csrf())
                                .param("email", emailDono)
                                .param("senha", "outra-senha-456"))))
                .isEqualTo("/entrar/codigo");
        // O link não serve de novo
        assertThat(outro.abrir(get("/senha/nova").param("token", token))
                        .getResponse()
                        .getContentAsString())
                .contains("Link inválido");
    }

    @Test
    void senhaNovaCurtaMostraErroENaoGastaOLink() throws Exception {
        String token = pedirLinkDeSenha(emailDono);

        var r = new Navegador(mvc)
                .abrir(post("/senha/nova").with(csrf()).param("token", token).param("senha", "curta"));

        assertThat(r.getResponse().getContentAsString()).contains("pelo menos 10 caracteres");
        assertThat(new Navegador(mvc)
                        .abrir(get("/senha/nova").param("token", token))
                        .getResponse()
                        .getContentAsString())
                .contains("Nova senha");
    }
}
