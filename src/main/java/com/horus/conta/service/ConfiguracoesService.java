package com.horus.conta.service;

import com.horus.identity.domain.Empresa;
import com.horus.identity.repository.EmpresaRepository;
import com.horus.identity.service.CadastroRecusado;
import com.horus.shared.auditoria.Acao;
import com.horus.shared.auditoria.Auditoria;
import com.horus.shared.tenant.TenantContext;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dados e regras de segurança da empresa do contexto atual. Só o DONO chega aqui (regra em SegurancaConfig). */
@Service
public class ConfiguracoesService {

    /** Fusos do Brasil oferecidos na tela. */
    public static final List<String> FUSOS = List.of(
            "America/Bahia",
            "America/Sao_Paulo",
            "America/Recife",
            "America/Fortaleza",
            "America/Maceio",
            "America/Belem",
            "America/Araguaina",
            "America/Santarem",
            "America/Manaus",
            "America/Boa_Vista",
            "America/Cuiaba",
            "America/Campo_Grande",
            "America/Porto_Velho",
            "America/Rio_Branco",
            "America/Noronha");

    private final EmpresaRepository empresas;
    private final Auditoria auditoria;

    ConfiguracoesService(EmpresaRepository empresas, Auditoria auditoria) {
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public Empresa empresa() {
        return empresas.findById(TenantContext.empresaAtual().orElseThrow()).orElseThrow();
    }

    @Transactional
    public void alterarDados(String nome, String documento, String telefone, String fuso) {
        String nomeLimpo = nome == null ? "" : nome.strip();
        if (nomeLimpo.length() < 2 || nomeLimpo.length() > 120) {
            throw new CadastroRecusado("nome", "O nome da empresa precisa ter entre 2 e 120 caracteres.");
        }
        String doc = soDigitos(documento);
        if (!doc.isEmpty() && !Documentos.valido(doc)) {
            throw new CadastroRecusado("documento", "CPF ou CNPJ inválido. Confira os números.");
        }
        String tel = soDigitos(telefone);
        if (!tel.isEmpty() && (tel.length() < 10 || tel.length() > 11)) {
            throw new CadastroRecusado("telefone", "Telefone com DDD: 10 ou 11 números.");
        }
        if (!FUSOS.contains(fuso)) {
            throw new CadastroRecusado("fuso", "Escolha um fuso horário da lista.");
        }
        empresa().alterarDados(nomeLimpo, doc.isEmpty() ? null : doc, tel.isEmpty() ? null : tel, fuso);
        auditoria.registrar(Acao.EMPRESA_ALTERADA, nomeLimpo);
    }

    @Transactional
    public void alterarSeguranca(boolean exigir2faCliente, int sessaoMaxHoras) {
        if (sessaoMaxHoras < 1 || sessaoMaxHoras > 24) {
            throw new CadastroRecusado("sessao", "A sessão máxima vai de 1 a 24 horas.");
        }
        empresa().alterarSeguranca(exigir2faCliente, sessaoMaxHoras);
        auditoria.registrar(
                Acao.SEGURANCA_ALTERADA,
                "2FA de clientes: " + (exigir2faCliente ? "obrigatório" : "opcional") + "; sessão máxima: "
                        + sessaoMaxHoras + " h");
    }

    private static String soDigitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }
}
