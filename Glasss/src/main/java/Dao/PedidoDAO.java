package Dao;

import ConexionDB.CifradoAES;
import ConexionDB.Conexion;
import ConexionDB.IdManual;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Consultas y cambios del flujo de pedidos usado por Angular. */
public class PedidoDAO {
    public List<Map<String, Object>> listar() {
        List<Map<String, Object>> filas = new ArrayList<>();
        String sql = "SELECT p.pedido_id,p.cliente_id,c.nombre AS cliente,p.estado_pedido_id,ep.nombre_estado,p.prioridad_id,pr.nombre_prioridad,"
                + "p.fecha_pedido,p.fecha_entrega_programada,v.venta_id,v.total,e.envio_id,e.direccion_id,e.costo_envio "
                + "FROM pedido p LEFT JOIN cliente c ON c.cliente_id=p.cliente_id LEFT JOIN estado_pedido ep ON ep.estado_pedido_id=p.estado_pedido_id "
                + "LEFT JOIN prioridad pr ON pr.prioridad_id=p.prioridad_id LEFT JOIN venta v ON v.pedido_id=p.pedido_id "
                + "LEFT JOIN envio e ON e.pedido_id=p.pedido_id ORDER BY p.fecha_pedido DESC";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("pedido_id"); Map<String, Object> envio = null;
                Object envioId = rs.getObject("envio_id");
                if (envioId != null) { envio = new LinkedHashMap<>(); envio.put("envioId", ((Number) envioId).intValue()); envio.put("direccionId", rs.getObject("direccion_id")); envio.put("costoEnvio", rs.getBigDecimal("costo_envio")); }
                Map<String, Object> m = new LinkedHashMap<>(); m.put("pedidoId", id); m.put("clienteId", rs.getInt("cliente_id"));
                String nombreCliente = CifradoAES.descifrar(rs.getString("cliente"));
                m.put("id", id); m.put("descripcion", "Pedido #" + id + " - " + (nombreCliente == null ? "" : nombreCliente));
                m.put("nombreCliente", nombreCliente); m.put("estadoPedidoId", rs.getInt("estado_pedido_id"));
                m.put("estadoPedido", rs.getString("nombre_estado")); m.put("prioridadId", rs.getInt("prioridad_id")); m.put("nombrePrioridad", rs.getString("nombre_prioridad"));
                m.put("fechaPedido", rs.getTimestamp("fecha_pedido")); m.put("fechaEntregaProgramada", rs.getTimestamp("fecha_entrega_programada"));
                m.put("ventaId", (Integer) rs.getObject("venta_id")); m.put("total", rs.getBigDecimal("total")); m.put("detalles", detalles(con, id)); m.put("envio", envio); filas.add(m);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return filas;
    }

    public Map<String, Object> buscar(int id) { return listar().stream().filter(p -> ((Number) p.get("pedidoId")).intValue() == id).findFirst().orElse(null); }

    private List<Map<String, Object>> detalles(Connection con, int pedidoId) throws SQLException {
        List<Map<String, Object>> lista = new ArrayList<>();
        String sql = "SELECT dv.producto_id,dv.cantidad,dv.precio_unitario FROM venta v JOIN detalle_venta dv ON dv.venta_id=v.venta_id WHERE v.pedido_id=? ORDER BY dv.detalle_venta_id";
        try (PreparedStatement ps = con.prepareStatement(sql)) { ps.setInt(1, pedidoId); try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { Map<String, Object> d = new LinkedHashMap<>(); d.put("productoId", rs.getInt("producto_id")); d.put("cantidad", rs.getInt("cantidad")); d.put("precioUnitario", rs.getBigDecimal("precio_unitario")); lista.add(d); }
        }}
        return lista;
    }

    public Integer crear(JsonObject body) {
        JsonArray detalles = body.has("detalles") && body.get("detalles").isJsonArray() ? body.getAsJsonArray("detalles") : new JsonArray();
        if (detalles.isEmpty()) return null;
        int clienteId = intValue(body, "clienteId"), prioridadId = intValue(body, "prioridadId");
        if (clienteId <= 0 || prioridadId <= 0) return null;
        Timestamp entrega = timestamp(body, "fechaEntregaProgramada");
        Connection con = null;
        try {
            con = Conexion.getConexion(); con.setAutoCommit(false);
            int empleadoId;
            try (PreparedStatement ps = con.prepareStatement("SELECT MIN(empleado_id) FROM empleado"); ResultSet rs = ps.executeQuery()) { rs.next(); empleadoId = rs.getInt(1); if (rs.wasNull()) throw new SQLException("No hay empleado para asignar al pedido."); }
            int estadoPedido = catalogoId(con, "estado_pedido", "estado_pedido_id", "nombre_estado", "Pendiente");
            int estadoVenta = catalogoId(con, "estado_venta", "estado_venta_id", "nombre_estado", "Pendiente");
            int pedidoId = IdManual.siguiente(con, "pedido", "pedido_id");
            try (PreparedStatement ps = con.prepareStatement("INSERT INTO pedido (pedido_id,cliente_id,empleado_id,estado_pedido_id,prioridad_id,fecha_pedido,fecha_entrega_programada) VALUES (?,?,?,?,?,?,NOW()) RETURNING pedido_id")) {
                ps.setInt(1, pedidoId); ps.setInt(2, clienteId); ps.setInt(3, empleadoId); ps.setInt(4, estadoPedido); ps.setInt(5, prioridadId); ps.setTimestamp(6, entrega);
                try (ResultSet rs = ps.executeQuery()) { if (!rs.next()) throw new SQLException("No se generó pedido."); pedidoId = rs.getInt(1); }
            }
            BigDecimal total = BigDecimal.ZERO;
            for (var d : detalles) {
                JsonObject item = d.getAsJsonObject(); int productoId = intValue(item, "productoId"), cantidad = intValue(item, "cantidad");
                if (productoId <= 0 || cantidad <= 0) throw new SQLException("Detalle de pedido inválido.");
                try (PreparedStatement ps = con.prepareStatement("SELECT precio FROM producto WHERE producto_id=?")) {
                    ps.setInt(1, productoId); try (ResultSet rs = ps.executeQuery()) { if (!rs.next()) throw new SQLException("Producto no encontrado."); total = total.add(rs.getBigDecimal(1).multiply(BigDecimal.valueOf(cantidad))); }
                }
            }
            int ventaId = IdManual.siguiente(con, "venta", "venta_id");
            try (PreparedStatement ps = con.prepareStatement("INSERT INTO venta (venta_id,empleado_id,cliente_id,metodo_pago_id,estado_venta_id,pedido_id,fecha_venta,fecha_entrega_programada,total) VALUES (?,?,?,NULL,?,?,NOW(),?,?) RETURNING venta_id")) {
                ps.setInt(1, ventaId); ps.setInt(2, empleadoId); ps.setInt(3, clienteId); ps.setInt(4, estadoVenta); ps.setInt(5, pedidoId); ps.setTimestamp(6, entrega); ps.setBigDecimal(7, total);
                try (ResultSet rs = ps.executeQuery()) { if (!rs.next()) throw new SQLException("No se generó la venta."); ventaId = rs.getInt(1); }
            }
            try (PreparedStatement ps = con.prepareStatement("INSERT INTO detalle_venta (detalle_venta_id,venta_id,producto_id,cantidad,precio_unitario,subtotal) SELECT ?,?,producto_id,?,precio,precio*? FROM producto WHERE producto_id=?")) {
                for (var d : detalles) { JsonObject item = d.getAsJsonObject(); int productoId = intValue(item, "productoId"), cantidad = intValue(item, "cantidad"); ps.setInt(1, IdManual.siguiente(con, "detalle_venta", "detalle_venta_id")); ps.setInt(2, ventaId); ps.setInt(3, cantidad); ps.setInt(4, cantidad); ps.setInt(5, productoId); ps.addBatch(); }
                ps.executeBatch();
            }
            if (body.has("envio") && body.get("envio").isJsonObject()) {
                JsonObject ev = body.getAsJsonObject("envio");
                try (PreparedStatement ps = con.prepareStatement("INSERT INTO envio (envio_id,pedido_id,direccion_id,empleado_id,costo_envio,fecha_salida,notas) VALUES (?,?,?,?,?,NULL,NULL)")) {
                    ps.setInt(1, IdManual.siguiente(con, "envio", "envio_id")); ps.setInt(2, pedidoId); ps.setInt(3, intValue(ev, "direccionId")); ps.setInt(4, empleadoId); ps.setBigDecimal(5, ev.has("costoEnvio") ? ev.get("costoEnvio").getAsBigDecimal() : BigDecimal.ZERO); ps.executeUpdate();
                }
            }
            con.commit(); return pedidoId;
        } catch (SQLException e) { if (con != null) try { con.rollback(); } catch (SQLException ignored) { } e.printStackTrace(); return null; }
        finally { if (con != null) try { con.setAutoCommit(true); con.close(); } catch (SQLException ignored) { } }
    }

    public boolean actualizarBasico(int pedidoId, JsonObject body) {
        JsonArray detalles = body.has("detalles") && body.get("detalles").isJsonArray() ? body.getAsJsonArray("detalles") : new JsonArray();
        int clienteId = intValue(body, "clienteId"), prioridadId = intValue(body, "prioridadId");
        if (clienteId <= 0 || prioridadId <= 0 || detalles.isEmpty()) return false;
        Timestamp entrega = timestamp(body, "fechaEntregaProgramada"); Connection con = null;
        try {
            con = Conexion.getConexion(); con.setAutoCommit(false);
            int ventaId;
            try (PreparedStatement ps = con.prepareStatement("SELECT venta_id FROM venta WHERE pedido_id=?")) { ps.setInt(1,pedidoId); try(ResultSet rs=ps.executeQuery()){if(!rs.next())throw new SQLException("El pedido no tiene venta asociada.");ventaId=rs.getInt(1);} }
            try (PreparedStatement ps = con.prepareStatement("UPDATE pedido SET cliente_id=?,prioridad_id=?,fecha_entrega_programada=? WHERE pedido_id=?")) {
                ps.setInt(1,clienteId);ps.setInt(2,prioridadId);ps.setTimestamp(3,entrega);ps.setInt(4,pedidoId);if(ps.executeUpdate()!=1)throw new SQLException("Pedido no encontrado.");
            }
            BigDecimal total=BigDecimal.ZERO;
            for(var item:detalles){JsonObject d=item.getAsJsonObject();int productoId=intValue(d,"productoId"),cantidad=intValue(d,"cantidad");
                try(PreparedStatement ps=con.prepareStatement("SELECT precio FROM producto WHERE producto_id=?")){ps.setInt(1,productoId);try(ResultSet rs=ps.executeQuery()){if(!rs.next()||cantidad<1)throw new SQLException("Detalle inválido.");total=total.add(rs.getBigDecimal(1).multiply(BigDecimal.valueOf(cantidad)));}}
            }
            try(PreparedStatement ps=con.prepareStatement("UPDATE venta SET cliente_id=?,fecha_entrega_programada=?,total=? WHERE venta_id=?")){ps.setInt(1,clienteId);ps.setTimestamp(2,entrega);ps.setBigDecimal(3,total);ps.setInt(4,ventaId);ps.executeUpdate();}
            try(PreparedStatement ps=con.prepareStatement("DELETE FROM detalle_venta WHERE venta_id=?")){ps.setInt(1,ventaId);ps.executeUpdate();}
            try(PreparedStatement ps=con.prepareStatement("INSERT INTO detalle_venta (detalle_venta_id,venta_id,producto_id,cantidad,precio_unitario,subtotal) SELECT ?,?,producto_id,?,precio,precio*? FROM producto WHERE producto_id=?")){
                for(var item:detalles){JsonObject d=item.getAsJsonObject();int productId=intValue(d,"productoId"),cantidad=intValue(d,"cantidad");ps.setInt(1,IdManual.siguiente(con,"detalle_venta","detalle_venta_id"));ps.setInt(2,ventaId);ps.setInt(3,cantidad);ps.setInt(4,cantidad);ps.setInt(5,productId);ps.addBatch();}ps.executeBatch();
            }
            if(body.has("envio")&&!body.get("envio").isJsonNull()&&body.get("envio").isJsonObject()){
                JsonObject e=body.getAsJsonObject("envio");
                try(PreparedStatement ps=con.prepareStatement("UPDATE envio SET direccion_id=?,costo_envio=? WHERE pedido_id=?")){ps.setInt(1,intValue(e,"direccionId"));ps.setBigDecimal(2,e.has("costoEnvio")?e.get("costoEnvio").getAsBigDecimal():BigDecimal.ZERO);ps.setInt(3,pedidoId);if(ps.executeUpdate()==0){try(PreparedStatement add=con.prepareStatement("INSERT INTO envio (envio_id,pedido_id,direccion_id,empleado_id,costo_envio) VALUES (?,?,?,NULL,?)")){add.setInt(1,IdManual.siguiente(con,"envio","envio_id"));add.setInt(2,pedidoId);add.setInt(3,intValue(e,"direccionId"));add.setBigDecimal(4,e.has("costoEnvio")?e.get("costoEnvio").getAsBigDecimal():BigDecimal.ZERO);add.executeUpdate();}}}
            }else{try(PreparedStatement ps=con.prepareStatement("DELETE FROM envio WHERE pedido_id=?")){ps.setInt(1,pedidoId);ps.executeUpdate();}}
            con.commit();return true;
        }catch(SQLException e){if(con!=null)try{con.rollback();}catch(SQLException ignored){}e.printStackTrace();return false;}
        finally{if(con!=null)try{con.setAutoCommit(true);con.close();}catch(SQLException ignored){}}
    }

    public boolean cambiarEstado(int id, int estadoId) { return update("UPDATE pedido SET estado_pedido_id=? WHERE pedido_id=?", estadoId, id); }
    public boolean cambiarPrioridad(int id, int prioridadId) { return update("UPDATE pedido SET prioridad_id=? WHERE pedido_id=?", prioridadId, id); }
    public Integer idEstado(String nombre) {
        String sql="SELECT estado_pedido_id FROM estado_pedido WHERE lower(nombre_estado)=lower(?) ORDER BY estado_pedido_id LIMIT 1";
        try(Connection con=Conexion.getConexion();PreparedStatement ps=con.prepareStatement(sql)){ps.setString(1,nombre);try(ResultSet rs=ps.executeQuery()){return rs.next()?rs.getInt(1):null;}}
        catch(SQLException e){e.printStackTrace();return null;}
    }
    public boolean existeCatalogo(String tabla, String idCol, int id) {
        String sql = "SELECT 1 FROM " + tabla + " WHERE " + idCol + "=?";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) { ps.setInt(1, id); try (ResultSet rs = ps.executeQuery()) { return rs.next(); } }
        catch (SQLException e) { e.printStackTrace(); return false; }
    }
    private boolean update(String sql, int x, int id) { try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) { ps.setInt(1, x); ps.setInt(2, id); return ps.executeUpdate() == 1; } catch (SQLException e) { e.printStackTrace(); return false; } }
    private int catalogoId(Connection con, String table, String idCol, String nameCol, String value) throws SQLException {
        String sql = "SELECT " + idCol + " FROM " + table + " WHERE lower(" + nameCol + ")=lower(?) ORDER BY " + idCol + " LIMIT 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) { ps.setString(1, value); try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getInt(1); } }
        try (PreparedStatement ps = con.prepareStatement("SELECT MIN(" + idCol + ") FROM " + table); ResultSet rs = ps.executeQuery()) { rs.next(); int id = rs.getInt(1); if (rs.wasNull()) throw new SQLException("Catálogo " + table + " vacío."); return id; }
    }
    private static int intValue(JsonObject j, String k) { try { return j.get(k).getAsInt(); } catch (Exception e) { return 0; } }
    private Timestamp timestamp(JsonObject j, String k) { try { String s=j.get(k).getAsString(); return Timestamp.valueOf(LocalDateTime.parse(s.length()==16?s+":00":s)); } catch(Exception e) { return null; } }
}
