package com.horus.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.cripto.Cifra;
import com.horus.shared.tenant.TenantContext;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import java.time.Instant;
import org.springframework.test.web.servlet.MockMvc;

/** Atalhos para criar contas reais pelo fluxo da tela, como um usuário faria. */
public final class Contas {

    public static final String SENHA = "senha-forte-123";

    private Contas() {}

    /** Cadastra a empresa, ativa o 2FA do dono e devolve o navegador já no painel. */
    public static Navegador donoLogado(MockMvc mvc, UsuarioRepository usuarios, Cifra cifra, String email)
            throws Exception {
        Navegador nav = new Navegador(mvc);
        nav.abrir(post("/cadastro")
                .with(csrf())
                .param("nomeEmpresa", "Empresa de " + email)
                .param("nome", "Dono")
                .param("email", email)
                .param("senha", SENHA));
        nav.abrir(get("/2fa/configurar"));
        var r = nav.abrir(post("/2fa/configurar").with(csrf()).param("codigo", codigo(usuarios, cifra, email)));
        assertThat(Navegador.destino(r)).isEqualTo("/?2fa=ativado");
        return nav;
    }

    public static String codigo(UsuarioRepository usuarios, Cifra cifra, String email) throws Exception {
        Usuario u = TenantContext.comoSistema(() -> usuarios.findByEmail(email)).orElseThrow();
        String segredo = cifra.decifrar(u.getTotpSegredoCifrado());
        return new DefaultCodeGenerator().generate(segredo, Instant.now().getEpochSecond() / 30);
    }
}
