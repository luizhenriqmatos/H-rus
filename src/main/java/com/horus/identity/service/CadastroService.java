package com.horus.identity.service;

import com.horus.identity.domain.Empresa;
import com.horus.identity.domain.Papel;
import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.EmpresaRepository;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.tenant.TenantContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Cria uma empresa nova com seu primeiro usuário (DONO). */
@Service
public class CadastroService {

    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final PoliticaDeSenha politica;
    private final TransactionTemplate transacao;

    CadastroService(
            EmpresaRepository empresas,
            UsuarioRepository usuarios,
            PasswordEncoder codificador,
            PoliticaDeSenha politica,
            TransactionTemplate transacao) {
        this.empresas = empresas;
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.politica = politica;
        this.transacao = transacao;
    }

    public record NovoCadastro(String nomeEmpresa, String nome, String email, String senha) {}

    /**
     * @throws CadastroRecusado se o e-mail já existe ou a senha não atende à política
     */
    public Usuario cadastrar(NovoCadastro dados) {
        String email = Usuario.normalizarEmail(dados.email());
        politica.validar(dados.senha(), email);
        if (TenantContext.comoSistema(() -> usuarios.existsByEmail(email))) {
            throw new CadastroRecusado("email", "Já existe uma conta com este e-mail.");
        }

        // Empresa e dono na mesma transação: ou os dois existem, ou nenhum.
        // O contexto da empresa é aberto ANTES da transação: o Hibernate lê a empresa ao abrir a sessão.
        Empresa empresa = new Empresa(dados.nomeEmpresa());
        String hash = codificador.encode(dados.senha());
        try {
            return TenantContext.executarComo(
                    empresa.getId(),
                    () -> transacao.execute(status -> {
                        empresas.save(empresa);
                        Usuario dono = new Usuario(dados.nome(), email, Papel.DONO);
                        dono.definirSenha(hash);
                        return usuarios.save(dono);
                    }));
        } catch (DataIntegrityViolationException erro) {
            if (violouEmailUnico(erro)) {
                // Dois cadastros simultâneos com o mesmo e-mail: o índice único segura o segundo.
                throw new CadastroRecusado("email", "Já existe uma conta com este e-mail.");
            }
            throw erro;
        }
    }

    private static boolean violouEmailUnico(DataIntegrityViolationException erro) {
        String mensagem = erro.getMostSpecificCause().getMessage();
        return mensagem != null && mensagem.contains("usuario_email_uk");
    }
}
