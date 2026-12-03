package com.horus.identity.web;

import com.horus.identity.service.CadastroService.NovoCadastro;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados que chegam da tela de cadastro. A política de senha completa é aplicada no serviço. */
record CadastroForm(
        @NotBlank(message = "Informe o nome da empresa.")
        @Size(min = 2, max = 120, message = "O nome da empresa precisa ter entre 2 e 120 caracteres.")
        String nomeEmpresa,

        @NotBlank(message = "Informe seu nome.") @Size(max = 120, message = "Nome muito longo.")
        String nome,

        @NotBlank(message = "Informe o e-mail.")
        @Email(message = "E-mail inválido.")
        @Size(max = 254, message = "E-mail muito longo.")
        String email,

        @NotBlank(message = "Informe a senha.") String senha) {

    static CadastroForm vazio() {
        return new CadastroForm("", "", "", "");
    }

    NovoCadastro paraServico() {
        return new NovoCadastro(nomeEmpresa, nome, email, senha);
    }
}
