package com.horus.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.EmpresaRepository;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.tenant.TenantContext;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class CadastroServiceTest {

    EmpresaRepository empresas = mock(EmpresaRepository.class);
    UsuarioRepository usuarios = mock(UsuarioRepository.class);
    PasswordEncoder codificador = mock(PasswordEncoder.class);
    TransactionTemplate transacao = mock(TransactionTemplate.class);
    CadastroService servico = new CadastroService(empresas, usuarios, codificador, new PoliticaDeSenha(), transacao);

    CadastroService.NovoCadastro dados =
            new CadastroService.NovoCadastro("Mercado B", "Bia", "Bia@Mercado.com", "senha-forte-123");

    @BeforeEach
    @SuppressWarnings("unchecked")
    void transacaoExecutaDireto() {
        when(codificador.encode(any())).thenReturn("hash");
        when(transacao.execute(any()))
                .thenAnswer(chamada -> ((TransactionCallback<Object>) chamada.getArgument(0)).doInTransaction(null));
    }

    @Test
    void gravaDonoDentroDoContextoDaEmpresa() {
        when(usuarios.save(any())).thenAnswer(chamada -> {
            assertThat(TenantContext.empresaAtual()).isPresent();
            return chamada.getArgument(0);
        });

        Usuario dono = servico.cadastrar(dados);

        assertThat(dono.getEmail()).isEqualTo("bia@mercado.com");
        assertThat(dono.getSenhaHash()).isEqualTo("hash");
        assertThat(TenantContext.empresaAtual()).isEmpty();
    }

    @Test
    void corridaNoMesmoEmailViraMensagemDeEmailRepetido() {
        when(usuarios.save(any()))
                .thenThrow(new DataIntegrityViolationException(
                        "duplicado", new SQLException("duplicate key value violates \"usuario_email_uk\"")));

        assertThatThrownBy(() -> servico.cadastrar(dados))
                .isInstanceOf(CadastroRecusado.class)
                .hasMessageContaining("Já existe uma conta");
    }

    @Test
    void outraViolacaoDoBancoNaoEhMascarada() {
        when(usuarios.save(any()))
                .thenThrow(new DataIntegrityViolationException("fk", new SQLException("violates foreign key")));

        assertThatThrownBy(() -> servico.cadastrar(dados)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
