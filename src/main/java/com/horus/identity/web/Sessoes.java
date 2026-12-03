package com.horus.identity.web;

import com.horus.identity.service.SessoesAbertas;
import com.horus.identity.service.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Collection;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/** Troca o que a sessão permite (ex.: de "falta o código" para "logado"), sempre com id de sessão novo. */
@Component
public class Sessoes {

    /** Duração máxima desta sessão, em horas (regra da empresa no momento do login). */
    public static final String ATRIBUTO_SESSAO_MAX_HORAS = "horus.sessaoMaxHoras";

    private final SecurityContextRepository contextos;

    Sessoes(SecurityContextRepository contextos) {
        this.contextos = contextos;
    }

    public void entrar(
            UsuarioAutenticado usuario,
            Collection<? extends GrantedAuthority> permissoes,
            HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        usuario.eraseCredentials();
        var autenticacao = UsernamePasswordAuthenticationToken.authenticated(usuario, null, permissoes);
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(contexto);
        requisicao.getSession(true);
        // Id de sessão novo a cada mudança de nível: evita fixação de sessão.
        requisicao.changeSessionId();
        requisicao.getSession().setAttribute(ATRIBUTO_SESSAO_MAX_HORAS, usuario.sessaoMaxHoras());
        contextos.saveContext(contexto, requisicao, resposta);
    }

    /** Troca os dados do usuário guardados na sessão (ex.: nome novo) sem mudar permissões nem o id da sessão. */
    public void atualizar(UsuarioAutenticado usuario, HttpServletRequest requisicao, HttpServletResponse resposta) {
        var atual = SecurityContextHolder.getContext().getAuthentication();
        var autenticacao = UsernamePasswordAuthenticationToken.authenticated(usuario, null, atual.getAuthorities());
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacao);
        SecurityContextHolder.setContext(contexto);
        contextos.saveContext(contexto, requisicao, resposta);
    }

    public void entrarCompleto(
            UsuarioAutenticado usuario, HttpServletRequest requisicao, HttpServletResponse resposta) {
        entrar(usuario, usuario.getAuthorities(), requisicao, resposta);
        marcarAparelho(requisicao);
    }

    /** Guarda navegador e rede na sessão, para a lista de Sessões abertas. */
    public static void marcarAparelho(HttpServletRequest requisicao) {
        var sessao = requisicao.getSession(true);
        sessao.setAttribute(
                SessoesAbertas.ATRIBUTO_NAVEGADOR, SessoesAbertas.resumirNavegador(requisicao.getHeader("User-Agent")));
        sessao.setAttribute(SessoesAbertas.ATRIBUTO_IP, requisicao.getRemoteAddr());
    }
}
