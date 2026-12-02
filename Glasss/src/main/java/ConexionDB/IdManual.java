package ConexionDB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.regex.Pattern;

/** Generates integer primary keys in application code for legacy tables without identity columns. */
public final class IdManual {
    private static final Pattern IDENTIFICADOR = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private IdManual() { }

    /**
     * Must be called inside a transaction. A transaction-scoped advisory lock
     * serializes allocations for this table/column without changing the schema.
     */
    public static int siguiente(Connection con, String tabla, String columna) throws SQLException {
        if (con == null || con.getAutoCommit()) {
            throw new SQLException("La asignacion manual de ID requiere una transaccion activa.");
        }
        validarIdentificador(tabla);
        validarIdentificador(columna);

        String clave = "glasss:id:" + tabla + "." + columna;
        try (PreparedStatement lock = con.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?))")) {
            lock.setString(1, clave);
            lock.execute();
        }

        String sql = "SELECT COALESCE(MAX(" + columna + "), 0) + 1 FROM " + tabla;
        try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new SQLException("No se pudo calcular el siguiente ID de " + tabla + ".");
            return rs.getInt(1);
        }
    }

    private static void validarIdentificador(String identificador) throws SQLException {
        if (identificador == null || !IDENTIFICADOR.matcher(identificador).matches()) {
            throw new SQLException("Identificador SQL no permitido para asignar IDs.");
        }
    }
}
