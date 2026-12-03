package com.horus.identity.service;

import com.horus.identity.domain.TokenAcesso.Tipo;
import com.horus.identity.domain.Usuario;
import com.horus.identity.repository.TokenAcessoRepository;
import com.horus.identity.repository.UsuarioRepository;
import com.horus.shared.auditoria.Acao;
import com.horus.shared.auditoria.Auditoria;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Usuários da empresa do contexto atual (o filtro do Hibernate já restringe à empresa). */
@Service
public class UsuariosService {

    private final UsuarioRepository usuarios;
    private final TokenAcessoRepository tokens;
    private final EncerradorDeSessoes sessoes;
    private final Clock relogio;
    private final Auditoria auditoria;
    private final CodigosRecuperacaoService codigosRecuperacao;

    UsuariosService(
            UsuarioRepository usuarios,
            TokenAcessoRepository tokens,
            EncerradorDeSessoes sessoes,
            Clock relogio,
            Auditoria auditoria,
            CodigosRecuperacaoService codigosRecuperacao) {
        this.codigosRecuperacao = codigosRecuperacao;
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.sessoes = sessoes;
        this.relogio = relogio;
        this.auditoria = auditoria;
    }

    public static class NaoEncontrado extends RuntimeException {}

    /**
     * Apaga o 2FA de alguém que perdeu o celular e os códigos. A pessoa é desconectada e configura de novo no
     * próximo login (se o papel exigir).
     */
    @Transactional
    public void redefinir2fa(UUID alvoId, UUID quemPede) {
        if (alvoId.equals(quemPede)) {
            throw new CadastroRecusado("usuario", "Para trocar o seu próprio celular, use Minha conta.");
        }
        Usuario alvo = usuarios.findById(alvoId).orElseThrow(NaoEncontrado::new);
        alvo.redefinir2fa();
        codigosRecuperacao.invalidarTodos(alvo.getId());
        sessoes.encerrarTodas(alvo.getEmail());
        auditoria.registrar(Acao.DOIS_FATORES_REDEFINIDO, alvo.getEmail());
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarios.findAllByOrderByNomeAsc();
    }

    /**
     * Desativa e derruba na hora todas as sessões abertas da pessoa. Usuário de outra empresa é tratado como
     * inexistente ({@link NaoEncontrado}), sem revelar que existe.
     */
    @Transactional
    public void desativar(UUID alvoId, UUID quemPede) {
        if (alvoId.equals(quemPede)) {
            throw new CadastroRecusado("usuario", "Você não pode desativar a própria conta.");
        }
        Usuario alvo = usuarios.findById(alvoId).orElseThrow(NaoEncontrado::new);
        alvo.desativar();
        tokens.invalidarPendentes(alvo.getId(), Tipo.CONVITE, relogio.instant());
        tokens.invalidarPendentes(alvo.getId(), Tipo.REDEFINIR_SENHA, relogio.instant());
        sessoes.encerrarTodas(alvo.getEmail());
        auditoria.registrar(Acao.USUARIO_DESATIVADO, alvo.getEmail());
    }
}
