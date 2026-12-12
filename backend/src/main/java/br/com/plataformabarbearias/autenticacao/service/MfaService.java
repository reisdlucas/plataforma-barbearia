package br.com.plataformabarbearias.autenticacao.service;

import br.com.plataformabarbearias.autenticacao.entity.ContaAutenticada;
import br.com.plataformabarbearias.autenticacao.repository.MfaRepository;
import br.com.plataformabarbearias.autenticacao.repository.MfaRepository.DesafioMfa;
import br.com.plataformabarbearias.autenticacao.repository.UsuarioAutenticacaoRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MfaService {

    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MfaRepository mfaRepository;
    private final UsuarioAutenticacaoRepository usuarioRepository;
    private final EmailTransacional emailTransacional;
    private final byte[] chaveCriptografia;

    public MfaService(MfaRepository mfaRepository, UsuarioAutenticacaoRepository usuarioRepository,
            EmailTransacional emailTransacional,
            @Value("${AUTH_ENCRYPTION_KEY_BASE64:}") String chaveBase64) {
        this.mfaRepository = mfaRepository;
        this.usuarioRepository = usuarioRepository;
        this.emailTransacional = emailTransacional;
        this.chaveCriptografia = decodificarChave(chaveBase64);
    }

    public ResultadoLogin iniciarLogin(ContaAutenticada conta) {
        boolean configuracaoObrigatoria = conta.papeis().stream()
                .anyMatch(papel -> papel.equals("ADMIN_GLOBAL") || papel.equals("GERENTE"));
        boolean mfaAtivo = mfaRepository.possuiMfaAtivo(conta.id());
        if (!configuracaoObrigatoria && !mfaAtivo) {
            return new ResultadoLogin(false, false, null, conta, List.of(), List.of());
        }
        String tokenDesafio = gerarToken();
        mfaRepository.criarDesafio(conta.id(), tokenDesafio);
        List<String> metodos = mfaAtivo ? mfaRepository.metodosAtivos(conta.id())
                : usuarioRepository.emailVerificado(conta.id()) ? List.of("TOTP", "EMAIL") : List.of("TOTP");
        if (metodos.equals(List.of("EMAIL"))) {
            enviarCodigoMfaEmail(conta);
        }
        return new ResultadoLogin(true, configuracaoObrigatoria && !mfaAtivo,
                tokenDesafio, null, List.of(), metodos);
    }

    public String iniciarConfiguracaoOpcional(ContaAutenticada conta) {
        if (mfaRepository.possuiMfaAtivo(conta.id())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O MFA já está configurado");
        }
        String tokenDesafio = gerarToken();
        mfaRepository.criarDesafio(conta.id(), tokenDesafio);
        return tokenDesafio;
    }

    public InicioTotp iniciarCadastroTotp(String tokenDesafio) {
        DesafioMfa desafio = exigirDesafio(tokenDesafio);
        ContaAutenticada conta = usuarioRepository.exigirPorId(desafio.userId());
        exigirMfaAindaNaoConfigurado(conta);
        exigirChaveCriptografia();
        String segredo = gerarSegredo();
        mfaRepository.salvarTotpPendente(conta.id(), criptografar(segredo));
        String rotulo = URLEncoder.encode("Barbearias:" + conta.email(), StandardCharsets.UTF_8);
        String uri = "otpauth://totp/" + rotulo + "?secret=" + segredo
                + "&issuer=Barbearias&algorithm=SHA1&digits=6&period=30";
        return new InicioTotp(uri, segredo);
    }

    public void iniciarCadastroEmail(String tokenDesafio) {
        DesafioMfa desafio = exigirDesafio(tokenDesafio);
        ContaAutenticada conta = usuarioRepository.exigirPorId(desafio.userId());
        exigirMfaAindaNaoConfigurado(conta);
        exigirEmailVerificado(conta);
        mfaRepository.salvarEmailMfaPendente(conta.id(), conta.email());
        enviarCodigoEmail(conta, "MFA", 5, true);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public ResultadoLogin confirmarCadastroEmail(String tokenDesafio, String codigo) {
        DesafioMfa desafio = exigirDesafio(tokenDesafio);
        ContaAutenticada conta = usuarioRepository.exigirPorId(desafio.userId());
        if (!consumirCodigoEmail(conta, "MFA", codigo)) {
            mfaRepository.falhaDesafio(desafio.id());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Código de autenticação inválido");
        }
        mfaRepository.ativarEmailMfa(conta.id());
        List<String> codigos = gerarCodigosRecuperacao();
        mfaRepository.substituirCodigosRecuperacao(conta.id(), codigos.stream()
                .map(this::hashCodigoRecuperacao).toList());
        if (!mfaRepository.consumirDesafio(desafio.id())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Desafio expirado ou já utilizado");
        }
        return new ResultadoLogin(false, false, null, conta, codigos, List.of("EMAIL"));
    }

    public void enviarCodigoParaDesafio(String tokenDesafio) {
        DesafioMfa desafio = exigirDesafio(tokenDesafio);
        ContaAutenticada conta = usuarioRepository.exigirPorId(desafio.userId());
        if (!mfaRepository.emailMfaAtivo(conta.id())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O código por e-mail não está configurado");
        }
        exigirEmailVerificado(conta);
        enviarCodigoEmail(conta, "MFA", 5, true);
    }

    public void solicitarVerificacaoEmail(ContaAutenticada conta) {
        if (!usuarioRepository.emailVerificado(conta.id())) {
            enviarCodigoEmail(conta, "VERIFY_CONTACT", 10, false);
        }
    }

    public void confirmarVerificacaoEmail(ContaAutenticada conta, String codigo) {
        if (!consumirCodigoEmail(conta, "VERIFY_CONTACT", codigo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código de confirmação inválido ou expirado");
        }
        usuarioRepository.marcarEmailVerificado(conta.id(), conta.email());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public ResultadoLogin confirmarCadastroTotp(String tokenDesafio, String codigo) {
        DesafioMfa desafio = exigirDesafio(tokenDesafio);
        ContaAutenticada conta = usuarioRepository.exigirPorId(desafio.userId());
        String segredo = obterSegredoTotp(conta.id());
        if (!validarCodigoTotp(segredo, codigo, Instant.now())) {
            mfaRepository.falhaDesafio(desafio.id());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Código de autenticação inválido");
        }
        mfaRepository.ativarTotp(conta.id());
        List<String> codigos = gerarCodigosRecuperacao();
        mfaRepository.substituirCodigosRecuperacao(conta.id(), codigos.stream()
                .map(this::hashCodigoRecuperacao).toList());
        if (!mfaRepository.consumirDesafio(desafio.id())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Desafio expirado ou já utilizado");
        }
        return new ResultadoLogin(false, false, null, conta, codigos, List.of("TOTP"));
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public ResultadoLogin verificar(String tokenDesafio, String codigo, String codigoRecuperacao, String metodo) {
        DesafioMfa desafio = exigirDesafio(tokenDesafio);
        ContaAutenticada conta = usuarioRepository.exigirPorId(desafio.userId());
        boolean valido;
        if (codigoRecuperacao != null && !codigoRecuperacao.isBlank()) {
            String codigoNormalizado = normalizarCodigoRecuperacao(codigoRecuperacao);
            valido = mfaRepository.consumirCodigoRecuperacao(conta.id(), hash(codigoNormalizado));
        } else if ("EMAIL".equalsIgnoreCase(metodo)) {
            valido = mfaRepository.emailMfaAtivo(conta.id()) && consumirCodigoEmail(conta, "MFA", codigo);
        } else {
            valido = mfaRepository.totpAtivo(conta.id())
                    && validarCodigoTotp(obterSegredoTotp(conta.id()), codigo, Instant.now());
        }
        if (!valido) {
            mfaRepository.falhaDesafio(desafio.id());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Código de autenticação inválido");
        }
        if (!mfaRepository.consumirDesafio(desafio.id())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Desafio expirado ou já utilizado");
        }
        return new ResultadoLogin(false, false, null, conta, List.of(), List.of());
    }

    private DesafioMfa exigirDesafio(String token) {
        return mfaRepository.buscarDesafio(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Desafio inválido, expirado ou já utilizado"));
    }

    private void exigirEmailVerificado(ContaAutenticada conta) {
        if (!usuarioRepository.emailVerificado(conta.id())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Confirme o endereço de e-mail antes de usar este método de autenticação");
        }
    }

    private void exigirMfaAindaNaoConfigurado(ContaAutenticada conta) {
        if (mfaRepository.possuiMfaAtivo(conta.id())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O MFA já está configurado; a alteração exige um fluxo autenticado de gerenciamento");
        }
    }

    private void enviarCodigoMfaEmail(ContaAutenticada conta) {
        exigirEmailVerificado(conta);
        enviarCodigoEmail(conta, "MFA", 5, true);
    }

    private void enviarCodigoEmail(ContaAutenticada conta, String finalidade, int validadeMinutos,
            boolean codigoMfa) {
        exigirChaveCriptografia();
        String codigo = String.format(java.util.Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        mfaRepository.criarCodigoEmail(conta.id(), conta.email(), finalidade, hmac(codigo), validadeMinutos);
        try {
            if (codigoMfa) {
                emailTransacional.enviarCodigoMfa(conta.email(), codigo);
            } else {
                emailTransacional.enviarCodigoVerificacao(conta.email(), codigo);
            }
        } catch (MailException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível enviar o código de segurança");
        }
    }

    private boolean consumirCodigoEmail(ContaAutenticada conta, String finalidade, String codigo) {
        exigirChaveCriptografia();
        if (codigo == null || !codigo.matches("[0-9]{6}")) {
            mfaRepository.falharCodigoEmail(conta.id(), finalidade);
            return false;
        }
        boolean consumido = mfaRepository.consumirCodigoEmail(conta.id(), conta.email(), finalidade, hmac(codigo));
        if (!consumido) {
            mfaRepository.falharCodigoEmail(conta.id(), finalidade);
        }
        return consumido;
    }

    private byte[] hmac(String codigo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(chaveCriptografia, "HmacSHA256"));
            return mac.doFinal(codigo.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Não foi possível proteger o código de e-mail", exception);
        }
    }

    private String obterSegredoTotp(java.util.UUID userId) {
        byte[] segredoCifrado = mfaRepository.buscarTotpCifrado(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Configure o MFA antes de continuar"));
        return descriptografar(segredoCifrado);
    }

    private boolean validarCodigoTotp(String segredoBase32, String codigo, Instant instante) {
        if (codigo == null || !codigo.matches("[0-9]{6}")) {
            return false;
        }
        long passoAtual = instante.getEpochSecond() / 30;
        for (long deslocamento = -1; deslocamento <= 1; deslocamento++) {
            byte[] esperado = gerarCodigoTotp(segredoBase32, passoAtual + deslocamento)
                    .getBytes(StandardCharsets.US_ASCII);
            if (MessageDigest.isEqual(esperado, codigo.getBytes(StandardCharsets.US_ASCII))) {
                return true;
            }
        }
        return false;
    }

    private String gerarCodigoTotp(String segredoBase32, long passo) {
        try {
            byte[] chave = decodificarBase32(segredoBase32);
            byte[] contador = new byte[8];
            for (int indice = 7; indice >= 0; indice--) {
                contador[indice] = (byte) (passo & 0xff);
                passo >>>= 8;
            }
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(chave, "HmacSHA1"));
            byte[] hash = mac.doFinal(contador);
            int deslocamento = hash[hash.length - 1] & 0x0f;
            int numero = ((hash[deslocamento] & 0x7f) << 24)
                    | ((hash[deslocamento + 1] & 0xff) << 16)
                    | ((hash[deslocamento + 2] & 0xff) << 8)
                    | (hash[deslocamento + 3] & 0xff);
            return String.format(java.util.Locale.ROOT, "%06d", numero % 1_000_000);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Não foi possível validar o TOTP", exception);
        }
    }

    private String gerarSegredo() {
        byte[] bytes = new byte[20];
        RANDOM.nextBytes(bytes);
        return codificarBase32(bytes);
    }

    private String codificarBase32(byte[] bytes) {
        StringBuilder resultado = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte valor : bytes) {
            buffer = (buffer << 8) | (valor & 0xff);
            bits += 8;
            while (bits >= 5) {
                resultado.append(BASE32.charAt((buffer >> (bits - 5)) & 0x1f));
                bits -= 5;
            }
        }
        if (bits > 0) {
            resultado.append(BASE32.charAt((buffer << (5 - bits)) & 0x1f));
        }
        return resultado.toString();
    }

    private byte[] decodificarBase32(String valor) {
        byte[] resultado = new byte[valor.length() * 5 / 8];
        int buffer = 0;
        int bits = 0;
        int indice = 0;
        for (char caractere : valor.toCharArray()) {
            int valorBase32 = BASE32.indexOf(caractere);
            if (valorBase32 < 0) {
                throw new IllegalArgumentException("Segredo TOTP inválido");
            }
            buffer = (buffer << 5) | valorBase32;
            bits += 5;
            if (bits >= 8) {
                resultado[indice++] = (byte) ((buffer >> (bits - 8)) & 0xff);
                bits -= 8;
            }
        }
        return resultado;
    }

    private List<String> gerarCodigosRecuperacao() {
        List<String> codigos = new ArrayList<>();
        for (int indice = 0; indice < 10; indice++) {
            byte[] codigo = new byte[16];
            RANDOM.nextBytes(codigo);
            String hexadecimal = HexFormat.of().formatHex(codigo).toUpperCase(java.util.Locale.ROOT);
            codigos.add(hexadecimal.replaceAll("(.{4})(?!$)", "$1-"));
        }
        return List.copyOf(codigos);
    }

    private String normalizarCodigoRecuperacao(String codigo) {
        return codigo.replace("-", "").trim().toUpperCase(java.util.Locale.ROOT);
    }

    private String hashCodigoRecuperacao(String codigo) {
        return hash(normalizarCodigoRecuperacao(codigo));
    }

    private String gerarToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("SHA-256 não está disponível", exception);
        }
    }

    private byte[] decodificarChave(String chaveBase64) {
        if (chaveBase64 == null || chaveBase64.isBlank()) {
            return null;
        }
        byte[] chave = Base64.getDecoder().decode(chaveBase64);
        if (chave.length != 32) {
            throw new IllegalStateException("AUTH_ENCRYPTION_KEY_BASE64 deve conter exatamente 32 bytes em Base64");
        }
        return chave;
    }

    private void exigirChaveCriptografia() {
        if (chaveCriptografia == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A configuração de criptografia MFA não está disponível");
        }
    }

    private byte[] criptografar(String segredo) {
        try {
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(chaveCriptografia, "AES"),
                    new GCMParameterSpec(128, nonce));
            byte[] cifra = cipher.doFinal(segredo.getBytes(StandardCharsets.UTF_8));
            byte[] saida = new byte[nonce.length + cifra.length];
            System.arraycopy(nonce, 0, saida, 0, nonce.length);
            System.arraycopy(cifra, 0, saida, nonce.length, cifra.length);
            return saida;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Não foi possível proteger o segredo MFA", exception);
        }
    }

    private String descriptografar(byte[] valor) {
        exigirChaveCriptografia();
        try {
            byte[] nonce = java.util.Arrays.copyOfRange(valor, 0, 12);
            byte[] cifra = java.util.Arrays.copyOfRange(valor, 12, valor.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(chaveCriptografia, "AES"),
                    new GCMParameterSpec(128, nonce));
            return new String(cipher.doFinal(cifra), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Não foi possível ler o segredo MFA", exception);
        }
    }

    public record ResultadoLogin(boolean mfaNecessario, boolean cadastroMfaNecessario,
            String tokenDesafio, ContaAutenticada conta, List<String> codigosRecuperacao,
            List<String> metodosMfa) {
    }

    public record InicioTotp(String uriOtpauth, String segredo) {
    }
}
