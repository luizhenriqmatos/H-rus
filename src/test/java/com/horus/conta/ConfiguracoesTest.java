package com.horus.conta;

import static com.horus.support.Contas.SENHA;
import static com.horus.support.Navegador.destino;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.horus.identity.repository.EmpresaRepository;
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
class ConfiguracoesTest extends BancoDeTeste {

    @Autowired
    MockMvc mvc;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    EmpresaRepository empresas;

    @Autowired
    Cifra cifra;

    @MockitoBean
    EnviadorEmail emails;

    String email = "dono-" + UUID.randomUUID() + "@corais.com";
    Navegador dono;
    UUID empresaId;

    @BeforeEach
    void entrar() throws Exception {
        dono = Contas.donoLogado(mvc, usuarios, cifra, email);
        empresaId = TenantContext.comoSistema(() -> usuarios.findByEmail(email))
                .orElseThrow()
                .getEmpresaId();
    }

    @Test
    void salvaDadosComCnpjValido() throws Exception {
        var r = dono.abrir(post("/configuracoes/dados")
                .with(csrf())
                .param("nome", "Pousada Vila dos Corais")
                .param("documento", "11.222.333/0001-81")
                .param("telefone", "(71) 99999-0000")
                .param("fuso", "America/Bahia"));

        assertThat(destino(r)).isEqualTo("/configuracoes");
        var e = empresas.findById(empresaId).orElseThrow();
        assertThat(e.getDocumento()).isEqualTo("11222333000181");
        assertThat(e.getTelefone()).isEqualTo("71999990000");
        assertThat(dono.abrir(get("/configuracoes")).getResponse().getContentAsString())
                .contains("11.222.333/0001-81");
    }

    @Test
    void recusaCpfComDigitoErrado() throws Exception {
        var r = dono.abrir(post("/configuracoes/dados")
                .with(csrf())
                .param("nome", "Pousada")
                .param("documento", "123.456.789-00")
                .param("fuso", "America/Bahia"));

        assertThat(r.getResponse().getContentAsString()).contains("CPF ou CNPJ inválido");
    }

    @Test
    void clienteNaoAbreConfiguracoes() throws Exception {
        Navegador cliente = cliente();

        assertThat(cliente.abrir(get("/configuracoes")).getResponse().getStatus())
                .isEqualTo(403);
    }

    @Test
    void exigir2faDeClientesValeNoProximoLogin() throws Exception {
        String emailCliente = convidarCliente();
        dono.abrir(post("/configuracoes/seguranca")
                .with(csrf())
                .param("exigir2faCliente", "true")
                .param("sessaoMaxHoras", "8"));

        var r = new Navegador(mvc)
                .abrir(post("/entrar").with(csrf()).param("email", emailCliente).param("senha", SENHA));

        assertThat(destino(r)).isEqualTo("/2fa/configurar");
        assertThat(empresas.findById(empresaId).orElseThrow().getSessaoMaxHoras())
                .isEqualTo(8);
    }

    @Test
    void auditoriaMostraAsAlteracoes() throws Exception {
        dono.abrir(post("/configuracoes/seguranca").with(csrf()).param("sessaoMaxHoras", "6"));

        String html = dono.abrir(get("/configuracoes/auditoria")).getResponse().getContentAsString();

        assertThat(html).contains("Regras de segurança alteradas").contains("sessão máxima: 6 h");
    }

    String convidarCliente() throws Exception {
        String emailCliente = "cliente-" + UUID.randomUUID() + "@x.com";
        dono.abrir(post("/usuarios/convites")
                .with(csrf())
                .param("email", emailCliente)
                .param("papel", "CLIENTE"));
        ArgumentCaptor<Mensagem> captor = ArgumentCaptor.forClass(Mensagem.class);
        verify(emails, atLeastOnce()).enviar(captor.capture());
        Matcher m = Pattern.compile("token=([A-Za-z0-9_-]+)")
                .matcher(captor.getValue().texto());
        assertThat(m.find()).isTrue();
        new Navegador(mvc)
                .abrir(post("/convite")
                        .with(csrf())
                        .param("token", m.group(1))
                        .param("nome", "Cid")
                        .param("senha", SENHA));
        return emailCliente;
    }

    Navegador cliente() throws Exception {
        String emailCliente = convidarCliente();
        Navegador nav = new Navegador(mvc);
        nav.abrir(post("/entrar").with(csrf()).param("email", emailCliente).param("senha", SENHA));
        return nav;
    }
}
