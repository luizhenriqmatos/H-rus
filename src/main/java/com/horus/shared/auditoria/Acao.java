package com.horus.shared.auditoria;

/** O que pode ser registrado na auditoria da empresa. O texto é o que aparece na tela. */
public enum Acao {
    CONVITE_ENVIADO("Convite enviado"),
    CONVITE_ACEITO("Convite aceito"),
    USUARIO_DESATIVADO("Usuário desativado"),
    SENHA_TROCADA("Senha trocada"),
    SENHA_REDEFINIDA("Senha redefinida por e-mail"),
    EMAIL_TROCADO("E-mail trocado"),
    CODIGOS_GERADOS("Códigos de recuperação gerados"),
    CODIGO_RECUPERACAO_USADO("Entrada com código de recuperação"),
    DOIS_FATORES_TROCADO("2FA configurado em outro celular"),
    DOIS_FATORES_REDEFINIDO("2FA redefinido pelo dono"),
    SESSAO_ENCERRADA("Sessão encerrada"),
    EMPRESA_ALTERADA("Dados da empresa alterados"),
    SEGURANCA_ALTERADA("Regras de segurança alteradas");

    private final String descricao;

    Acao(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }
}
