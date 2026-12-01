package Seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Hash PBKDF2 para contraseñas; acepta temporalmente las claves heredadas cifradas con AES. */
public final class PasswordHasher {
    private static final String PREFIJO = "pbkdf2-sha256";
    private static final int ITERACIONES = 600_000;
    private static final int BITS = 256;
    private static final int SAL_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() { }

    public static String hash(String password) {
        if (password == null || password.isEmpty()) throw new IllegalArgumentException("La contraseña no puede estar vacía.");
        byte[] salt = new byte[SAL_BYTES]; RANDOM.nextBytes(salt);
        byte[] derived = derivar(password.toCharArray(), salt, ITERACIONES);
        return PREFIJO + "$" + ITERACIONES + "$" + Base64.getEncoder().encodeToString(salt) + "$" + Base64.getEncoder().encodeToString(derived);
    }

    public static boolean esHash(String stored) { return stored != null && stored.startsWith(PREFIJO + "$"); }

    public static boolean verificar(String password, String stored) {
        if (password == null || stored == null) return false;
        if (!esHash(stored)) {
            return MessageDigest.isEqual(password.getBytes(StandardCharsets.UTF_8), stored.getBytes(StandardCharsets.UTF_8));
        }
        try {
            String[] parts = stored.split("\\$", -1);
            if (parts.length != 4 || !PREFIJO.equals(parts[0])) return false;
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < 100_000 || iterations > 2_000_000) return false;
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = derivar(password.toCharArray(), salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) { return false; }
    }

    private static byte[] derivar(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, BITS);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (Exception e) { throw new IllegalStateException("No se pudo generar el hash de la contraseña.", e); }
        finally { spec.clearPassword(); java.util.Arrays.fill(password, '\0'); }
    }
}
