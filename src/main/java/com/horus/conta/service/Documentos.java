package com.horus.conta.service;

/** Validação de CPF e CNPJ pelos dígitos verificadores. Recebe só dígitos. */
final class Documentos {

    private Documentos() {}

    static boolean valido(String digitos) {
        if (digitos == null
                || !digitos.matches("\\d+")
                || digitos.chars().distinct().count() == 1) {
            return false;
        }
        return switch (digitos.length()) {
            case 11 -> cpf(digitos);
            case 14 -> cnpj(digitos);
            default -> false;
        };
    }

    private static boolean cpf(String d) {
        return dv(d, 9, new int[] {10, 9, 8, 7, 6, 5, 4, 3, 2}) == d.charAt(9) - '0'
                && dv(d, 10, new int[] {11, 10, 9, 8, 7, 6, 5, 4, 3, 2}) == d.charAt(10) - '0';
    }

    private static boolean cnpj(String d) {
        return dv(d, 12, new int[] {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2}) == d.charAt(12) - '0'
                && dv(d, 13, new int[] {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2}) == d.charAt(13) - '0';
    }

    private static int dv(String d, int n, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < n; i++) {
            soma += (d.charAt(i) - '0') * pesos[i];
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
