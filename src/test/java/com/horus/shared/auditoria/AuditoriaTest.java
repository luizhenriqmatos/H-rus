package com.horus.shared.auditoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.cripto.Cifra;
import com.horus.shared.email.EnviadorEmail;
import com.horus.shared.tenant.TenantContext;
import com.horus.support.BancoDeTeste;
import com.horus.support.Contas;
import com.horus.support.Navegador;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AuditoriaTest extends BancoDeTeste {

    @Autowired
    MockMvc mvc;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    Cifra cifra;

    @Autowired
    Auditoria auditoria;

    @MockitoBean
    EnviadorEmail emails;

    UUID empresaDe(String email) {
        return TenantContext.comoSistema(() -> usuarios.findByEmail(email))
                .orElseThrow()
                .getEmpresaId();
    }

    @Test
    void conviteFicaNaAuditoriaSoDaPropriaEmpresa() throws Exception {
        String emailA = "a-" + UUID.randomUUID() + "@a.com";
        String emailB = "b-" + UUID.randomUUID() + "@b.com";
        Navegador donoA = Contas.donoLogado(mvc, usuarios, cifra, emailA);
        Contas.donoLogado(mvc, usuarios, cifra, emailB);
        String convidado = "op-" + UUID.randomUUID() + "@a.com";

        donoA.abrir(post("/usuarios/convites")
                .with(csrf())
                .param("email", convidado)
                .param("papel", "OPERADOR"));

        var deA = TenantContext.executarComo(empresaDe(emailA), auditoria::ultimas);
        assertThat(deA).first().satisfies(r -> {
            assertThat(r.acao()).isEqualTo(Acao.CONVITE_ENVIADO);
            assertThat(r.alvo()).contains(convidado);
            assertThat(r.quem()).isEqualTo("Dono");
            assertThat(r.ip()).isNotBlank();
        });
        var deB = TenantContext.executarComo(empresaDe(emailB), auditoria::ultimas);
        assertThat(deB)
                .noneMatch(r -> convidado.equals(r.alvo())
                        || (r.alvo() != null && r.alvo().contains(convidado)));
    }
}
