package Dao;

import ConexionDB.CifradoAES;
import ConexionDB.Conexion;
import ConexionDB.IdManual;
import Modelos.Envio;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EnvioDAO {
    public List<Map<String, Object>> listar() {
        List<Map<String, Object>> filas = new ArrayList<>();
        String sql = "SELECT e.envio_id,e.pedido_id,e.direccion_id,e.empleado_id,e.costo_envio,e.fecha_salida,e.fecha_entrega_real,e.notas,"
                + "p.estado_pedido_id,ep.nombre_estado,c.nombre AS nombre_cliente,c.telefono,d.calle,d.numero,d.colonia,d.ciudad,d.estado_geo,d.cp,"
                + "em.nombre AS nombre_empleado,em.ap_paterno AS empleado_ap FROM envio e JOIN pedido p ON p.pedido_id=e.pedido_id "
                + "LEFT JOIN estado_pedido ep ON ep.estado_pedido_id=p.estado_pedido_id LEFT JOIN cliente c ON c.cliente_id=p.cliente_id "
                + "LEFT JOIN direccion_cliente d ON d.direccion_id=e.direccion_id LEFT JOIN empleado em ON em.empleado_id=e.empleado_id ORDER BY e.envio_id DESC";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>(); m.put("envio_id", rs.getInt("envio_id")); m.put("pedido_id", rs.getInt("pedido_id"));
                m.put("direccion_id", rs.getInt("direccion_id")); m.put("empleado_id", (Integer) rs.getObject("empleado_id"));
                m.put("costo_envio", rs.getBigDecimal("costo_envio")); m.put("fecha_salida", rs.getTimestamp("fecha_salida"));
                m.put("fecha_entrega_real", rs.getTimestamp("fecha_entrega_real")); m.put("notas", rs.getString("notas"));
                m.put("estado", rs.getString("nombre_estado")); m.put("cliente", CifradoAES.descifrar(rs.getString("nombre_cliente")));
                m.put("telefono", CifradoAES.descifrar(rs.getString("telefono")));
                m.put("direccion", unir(CifradoAES.descifrar(rs.getString("calle")), CifradoAES.descifrar(rs.getString("numero")),
                        CifradoAES.descifrar(rs.getString("colonia")), CifradoAES.descifrar(rs.getString("ciudad")),
                        CifradoAES.descifrar(rs.getString("estado_geo")), CifradoAES.descifrar(rs.getString("cp"))));
                m.put("empleado", unir(CifradoAES.descifrar(rs.getString("nombre_empleado")), CifradoAES.descifrar(rs.getString("empleado_ap"))));
                filas.add(m);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return filas;
    }

    public boolean insertar(Envio e) {
        String sql = "INSERT INTO envio (envio_id,pedido_id,direccion_id,empleado_id,costo_envio,fecha_salida,fecha_entrega_real,notas) VALUES (?,?,?,?,?,?,?,?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            int id = IdManual.siguiente(con, "envio", "envio_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setInt(2, e.getPedidoId()); ps.setInt(3, e.getDireccionId()); ps.setObject(4, e.getEmpleadoId(), Types.INTEGER);
                ps.setBigDecimal(5, e.getCostoEnvio()); ps.setTimestamp(6, e.getFechaSalida()); ps.setTimestamp(7, e.getFechaEntregaReal()); ps.setString(8, e.getNotas());
                if (ps.executeUpdate() != 1) throw new SQLException("No se insertó el envío.");
            }
            con.commit();
            return true;
        } catch (SQLException ex) { ex.printStackTrace(); return false; }
    }

    public boolean actualizar(int id, Envio e) {
        String sql = "UPDATE envio SET pedido_id=?,direccion_id=?,empleado_id=?,costo_envio=?,fecha_salida=?,fecha_entrega_real=?,notas=? WHERE envio_id=?";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, e.getPedidoId()); ps.setInt(2, e.getDireccionId()); ps.setObject(3, e.getEmpleadoId(), Types.INTEGER);
            ps.setBigDecimal(4, e.getCostoEnvio()); ps.setTimestamp(5, e.getFechaSalida()); ps.setTimestamp(6, e.getFechaEntregaReal()); ps.setString(7, e.getNotas()); ps.setInt(8, id);
            return ps.executeUpdate() == 1;
        } catch (SQLException ex) { ex.printStackTrace(); return false; }
    }

    public boolean cambiarEstado(int id, String estado) {
        String alterno = "En camino".equalsIgnoreCase(estado) ? "En ruta" : "En camino";
        String sql = "UPDATE pedido SET estado_pedido_id=(SELECT estado_pedido_id FROM estado_pedido WHERE lower(nombre_estado)=lower(?) OR lower(nombre_estado)=lower(?) ORDER BY estado_pedido_id LIMIT 1) "
                + "WHERE pedido_id=(SELECT pedido_id FROM envio WHERE envio_id=?) AND EXISTS(SELECT 1 FROM estado_pedido WHERE lower(nombre_estado)=lower(?) OR lower(nombre_estado)=lower(?))";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, estado); ps.setString(2, alterno); ps.setInt(3, id); ps.setString(4, estado); ps.setString(5, alterno); return ps.executeUpdate() == 1;
        } catch (SQLException ex) { ex.printStackTrace(); return false; }
    }

    private String unir(String... valores) {
        return java.util.Arrays.stream(valores).filter(v -> v != null && !v.isBlank()).collect(java.util.stream.Collectors.joining(", "));
    }
}
