package com.gabrielsoares.banking.common.validation;

public final class CpfValidator {

    private CpfValidator() {
    }

    public static String normalize(String cpf) {
        if (cpf == null) {
            return "";
        }
        return cpf.replaceAll("\\D", "");
    }

    public static boolean isValid(String rawCpf) {
        String cpf = normalize(rawCpf);
        if (cpf.length() != 11 || cpf.chars().distinct().count() == 1) {
            return false;
        }

        int firstCheck = calculateCheckDigit(cpf, 9);
        int secondCheck = calculateCheckDigit(cpf, 10);

        return (cpf.charAt(9) - '0') == firstCheck && (cpf.charAt(10) - '0') == secondCheck;
    }

    private static int calculateCheckDigit(String cpf, int length) {
        int sum = 0;
        int weight = length + 1;
        for (int i = 0; i < length; i++) {
            sum += (cpf.charAt(i) - '0') * (weight - i);
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }
}
