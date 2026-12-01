package Seguridad;

import Modelos.Empleado;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.cdimascio.dotenv.Dotenv;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** JWT HS256 de acceso, con issuer y expiración verificados en cada petición. */
public final class JwtService {
    private static final String ISSUER = "glasss-api";
    private static final long TTL_SEGUNDOS = 30 * 60;
    private static final Gson GSON = new Gson();
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();
    private static final Dotenv DOTENV = cargarDotenv();

    private JwtService() { }

    public static String crear(Empleado empleado) {
        long ahora = Instant.now().getEpochSecond();
        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", ISSUER); claims.put("sub", String.valueOf(empleado.getEmpleadoId()));
        claims.put("rol", empleado.getRolId()); claims.put("iat", ahora); claims.put("exp", ahora + TTL_SEGUNDOS);
        String contenido = codificar(GSON.toJson(header)) + "." + codificar(GSON.toJson(claims));
        return contenido + "." + B64.encodeToString(firmar(contenido));
    }

    public static Claims validar(String token) {
        try {
            String[] partes = token == null ? new String[0] : token.split("\\.", -1);
            if (partes.length != 3) throw new IllegalArgumentException("JWT inválido.");
            String contenido = partes[0] + "." + partes[1];
            byte[] firmaRecibida = B64D.decode(partes[2]);
            if (!MessageDigest.isEqual(firmar(contenido), firmaRecibida)) throw new IllegalArgumentException("Firma JWT inválida.");
            JsonObject header = JsonParser.parseString(new String(B64D.decode(partes[0]), StandardCharsets.UTF_8)).getAsJsonObject();
            if (!"HS256".equals(header.has("alg") ? header.get("alg").getAsString() : null)
                    || !"JWT".equals(header.has("typ") ? header.get("typ").getAsString() : null)) throw new IllegalArgumentException("Algoritmo JWT no permitido.");
            JsonObject claims = JsonParser.parseString(new String(B64D.decode(partes[1]), StandardCharsets.UTF_8)).getAsJsonObject();
            if (!ISSUER.equals(claims.has("iss") ? claims.get("iss").getAsString() : null)) throw new IllegalArgumentException("Issuer JWT inválido.");
            long exp = claims.get("exp").getAsLong();
            if (exp <= Instant.now().getEpochSecond()) throw new IllegalArgumentException("JWT expirado.");
            int empleadoId = Integer.parseInt(claims.get("sub").getAsString());
            int rolId = claims.has("rol") && !claims.get("rol").isJsonNull() ? claims.get("rol").getAsInt() : 0;
            if (empleadoId <= 0) throw new IllegalArgumentException("Subject JWT inválido.");
            return new Claims(empleadoId, rolId, exp);
        } catch (RuntimeException e) { throw new IllegalArgumentException("Token inválido o expirado."); }
    }

    private static String codificar(String text) { return B64.encodeToString(text.getBytes(StandardCharsets.UTF_8)); }
    private static byte[] firmar(String content) {
        try { Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(secreto(), "HmacSHA256")); return mac.doFinal(content.getBytes(StandardCharsets.US_ASCII)); }
        catch (Exception e) { throw new IllegalStateException("No se pudo firmar el JWT.", e); }
    }
    private static byte[] secreto() {
        String value = System.getenv("JWT_SECRET");
        if (value == null || value.isBlank()) value = DOTENV.get("JWT_SECRET");
        if (value == null || value.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalStateException("Configura JWT_SECRET en el archivo .env o en el entorno del backend; requiere al menos 32 bytes aleatorios.");
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static Dotenv cargarDotenv() {
        Dotenv raiz = Dotenv.configure().ignoreIfMissing().load();
        if (raiz.get("JWT_SECRET") != null) return raiz;
        return Dotenv.configure().directory("src/main/resources").ignoreIfMissing().load();
    }

    public static final class Claims {
        public final int empleadoId; public final int rolId; public final long exp;
        private Claims(int empleadoId, int rolId, long exp) { this.empleadoId = empleadoId; this.rolId = rolId; this.exp = exp; }
    }
}
