package br.com.plataformabarbearias.barbearias.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CpfProtector {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final byte[] masterKey;

    public CpfProtector(@Value("${AUTH_ENCRYPTION_KEY_BASE64:}") String chaveBase64) {
        if (chaveBase64 == null || chaveBase64.isBlank()) {
            masterKey = null;
            return;
        }
        byte[] chave = Base64.getDecoder().decode(chaveBase64);
        if (chave.length != 32) {
            throw new IllegalStateException("AUTH_ENCRYPTION_KEY_BASE64 deve conter exatamente 32 bytes em Base64");
        }
        masterKey = chave;
    }

    public CpfProtegido proteger(String cpfInformado) {
        String cpf = cpfInformado.replaceAll("[^0-9]", "");
        if (!cpfValido(cpf)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CPF inválido");
        }
        if (masterKey == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A proteção de identificadores pessoais não está configurada");
        }
        try {
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(derivarChave("encryption"), "AES"),
                    new GCMParameterSpec(128, nonce));
            byte[] conteudo = cipher.doFinal(cpf.getBytes(StandardCharsets.US_ASCII));
            byte[] cifrado = Arrays.copyOf(nonce, nonce.length + conteudo.length);
            System.arraycopy(conteudo, 0, cifrado, nonce.length, conteudo.length);
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(derivarChave("fingerprint"), "HmacSHA256"));
            String fingerprint = HexFormat.of().formatHex(hmac.doFinal(cpf.getBytes(StandardCharsets.US_ASCII)));
            return new CpfProtegido(cifrado, fingerprint);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Não foi possível proteger o CPF", exception);
        }
    }

    public boolean cpfValido(String cpfInformado) {
        if (cpfInformado == null) {
            return false;
        }
        String cpf = cpfInformado.replaceAll("[^0-9]", "");
        if (!cpf.matches("[0-9]{11}") || cpf.chars().distinct().count() == 1) {
            return false;
        }
        int primeiroDigito = digitoVerificador(cpf, 9, 10);
        int segundoDigito = digitoVerificador(cpf, 10, 11);
        return cpf.charAt(9) - '0' == primeiroDigito && cpf.charAt(10) - '0' == segundoDigito;
    }

    private int digitoVerificador(String cpf, int tamanho, int pesoInicial) {
        int soma = 0;
        for (int indice = 0; indice < tamanho; indice++) {
            soma += (cpf.charAt(indice) - '0') * (pesoInicial - indice);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    private byte[] derivarChave(String finalidade) throws GeneralSecurityException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update(masterKey);
        return digest.digest(("plataforma-barbearias:cpf:" + finalidade).getBytes(StandardCharsets.UTF_8));
    }

    public record CpfProtegido(byte[] cifrado, String fingerprint) {
    }
}
