package com.horus.identity.web;

import com.horus.identity.service.Autoridades;
import com.horus.identity.service.TentativasLogin;
import com.horus.identity.service.UsuarioAutenticado;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * Depois da senha certa, decide o próximo passo: pedir o código, obrigar a configurar o 2FA ou liberar
 * o painel. Só no último caso a sessão recebe o papel do usuário.
 */
@Component
class LoginSucessoHandler implements AuthenticationSuccessHandler {

    private final Sessoes sessoes;
    private final TentativasLogin tentativas;
    private final SavedRequestAwareAuthenticationSuccessHandler padrao =
            new SavedRequestAwareAuthenticationSuccessHandler();

    LoginSucessoHandler(Sessoes sessoes, TentativasLogin tentativas) {
        this.sessoes = sessoes;
        this.tentativas = tentativas;
        padrao.setDefaultTargetUrl("/");
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest requisicao, HttpServletResponse resposta, Authentication autenticacao)
            throws IOException, ServletException {
        UsuarioAutenticado usuario = (UsuarioAutenticado) autenticacao.getPrincipal();
        if (usuario.temTotp()) {
            sessoes.entrar(usuario, Autoridades.so(Autoridades.FATOR_PENDENTE), requisicao, resposta);
            resposta.sendRedirect(requisicao.getContextPath() + "/entrar/codigo");
        } else if (usuario.precisaConfigurar2fa()) {
            sessoes.entrar(usuario, Autoridades.so(Autoridades.CONFIGURAR_2FA), requisicao, resposta);
            resposta.sendRedirect(requisicao.getContextPath() + "/2fa/configurar");
        } else {
            tentativas.registrarAcesso(usuario.id());
            Sessoes.marcarAparelho(requisicao);
            requisicao.getSession().setAttribute(Sessoes.ATRIBUTO_SESSAO_MAX_HORAS, usuario.sessaoMaxHoras());
            padrao.onAuthenticationSuccess(requisicao, resposta, autenticacao);
        }
    }
}
