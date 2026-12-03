package com.horus.shared.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import com.horus.identity.domain.Empresa;
import com.horus.identity.domain.Papel;
import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.EmpresaRepository;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.support.BancoDeTeste;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class IsolamentoEmpresaTest extends BancoDeTeste {

    @Autowired
    EmpresaRepository empresas;

    @Autowired
    UsuarioRepository usuarios;

    UUID empresaA;
    UUID empresaB;
    UUID usuarioDeB;

    @BeforeEach
    void cenario() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        empresaA = empresas.save(new Empresa("Pousada A " + sufixo)).getId();
        empresaB = empresas.save(new Empresa("Mercado B " + sufixo)).getId();

        TenantContext.executarComo(
                empresaA, () -> usuarios.save(new Usuario("Ana", "ana-" + sufixo + "@a.com", Papel.DONO)));
        usuarioDeB = TenantContext.executarComo(
                empresaB,
                () -> usuarios.save(new Usuario("Beto", "beto-" + sufixo + "@b.com", Papel.DONO))
                        .getId());
    }

    @Test
    void empresaSoEnxergaSeusUsuarios() {
        var vistos = TenantContext.executarComo(empresaA, () -> usuarios.findAll());

        assertThat(vistos).isNotEmpty().allMatch(u -> u.getEmpresaId().equals(empresaA));
    }

    @Test
    void empresaNaoAchaUsuarioDeOutraPorId() {
        var achado = TenantContext.executarComo(empresaA, () -> usuarios.findById(usuarioDeB));

        assertThat(achado).isEmpty();
    }

    @Test
    void usuarioCriadoRecebeAEmpresaDoContexto() {
        var criado = TenantContext.executarComo(
                empresaB,
                () -> usuarios.save(new Usuario("Caio", "caio-" + UUID.randomUUID() + "@b.com", Papel.OPERADOR)));

        assertThat(criado.getEmpresaId()).isEqualTo(empresaB);
    }

    @Test
    void semEmpresaNoContextoNadaAparece() {
        assertThat(usuarios.findAll()).isEmpty();
    }

    @Test
    void contextoDoSistemaEnxergaTodosParaLogin() {
        var achado = TenantContext.comoSistema(() -> usuarios.findById(usuarioDeB));

        assertThat(achado).isPresent();
    }

    @Test
    void emailFicaSempreEmMinusculo() {
        var criado = TenantContext.executarComo(
                empresaA,
                () -> usuarios.save(new Usuario("Duda", "  Duda-" + UUID.randomUUID() + "@A.COM ", Papel.CLIENTE)));

        assertThat(criado.getEmail()).isEqualTo(criado.getEmail().toLowerCase()).doesNotContain(" ");
    }
}
