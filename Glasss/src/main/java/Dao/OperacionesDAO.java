/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Dao;

import ConexionDB.Conexion;
import ConexionDB.IdManual;
import ConexionDB.CifradoAES;
import Modelos.Agenda;
import Modelos.Anticipo;
import Modelos.Compra;
import Modelos.DetalleCompra;
import Modelos.Envio;
import Modelos.PagoVenta;
import Modelos.Pedido;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.math.BigDecimal;
import java.sql.Date;

/**
 *
 * @author vicen
 */
public class OperacionesDAO {

    public Integer registrarCompra(Compra c) {
        String sqlCompra = "INSERT INTO compra (compra_id,proveedor_id, creado_en, fecha_esperada, estado_compra_id) VALUES (?, ?, NOW(), ?, ?)";
        String sqlDet = "INSERT INTO detalle_compra (detalle_compra_id,compra_id, ingrediente_id, cantidad, precio_unitario, subtotal) VALUES (?, ?, ?, ?, ?, ?)";

        Connection con = null;
        try {
            con = Conexion.getConexion();
            con.setAutoCommit(false);

            int compraId = IdManual.siguiente(con, "compra", "compra_id");
            try (PreparedStatement ps = con.prepareStatement(sqlCompra)) {
                ps.setInt(1, compraId); ps.setObject(2, c.getProveedorId(), Types.INTEGER);
                ps.setDate(3, c.getFechaEsperada()); ps.setObject(4, c.getEstadoCompraId(), Types.INTEGER);
                if (ps.executeUpdate() != 1) throw new SQLException("Purchase insert failed.");
            }

            if (compraId <= 0 || c.getDetalles() == null || c.getDetalles().isEmpty()) throw new SQLException("La compra requiere detalles.");
            if (c.getDetalles() != null) {
                try (PreparedStatement psDet = con.prepareStatement(sqlDet)) {
                    for (DetalleCompra dc : c.getDetalles()) {
                        BigDecimal subtotal = dc.getSubtotal() != null ? dc.getSubtotal() : dc.getCantidad().multiply(dc.getPrecioUnitario());
                        psDet.setInt(1, IdManual.siguiente(con, "detalle_compra", "detalle_compra_id"));
                        psDet.setInt(2, compraId);
                        psDet.setObject(3, dc.getIngredienteId(), Types.INTEGER);
                        psDet.setBigDecimal(4, dc.getCantidad());
                        psDet.setBigDecimal(5, dc.getPrecioUnitario());
                        psDet.setBigDecimal(6, subtotal);
                        psDet.addBatch();
                    }
                    psDet.executeBatch();
                }
            }
            con.commit();
            return compraId;
        } catch (SQLException e) {
            if (con != null) try { con.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            e.printStackTrace();
            return null;
        } finally {
            if (con != null) try { con.setAutoCommit(true); con.close(); } catch (SQLException e) { e.printStackTrace(); }
        }
    }

    public List<Map<String, Object>> listarCompras() {
        List<Map<String, Object>> filas = new ArrayList<>();
        String sql = "SELECT c.compra_id,c.proveedor_id,p.nombre AS nombre_proveedor,c.creado_en,c.fecha_esperada,ec.nombre_estado,"
                + "COALESCE(SUM(dc.subtotal),0) AS total FROM compra c LEFT JOIN proveedor p ON p.proveedor_id=c.proveedor_id "
                + "LEFT JOIN estado_compra ec ON ec.estado_compra_id=c.estado_compra_id LEFT JOIN detalle_compra dc ON dc.compra_id=c.compra_id "
                + "GROUP BY c.compra_id,p.nombre,ec.nombre_estado ORDER BY c.creado_en DESC";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>(); int id = rs.getInt("compra_id");
                m.put("compraId", id); m.put("proveedorId", (Integer) rs.getObject("proveedor_id"));
                m.put("nombreProveedor", CifradoAES.descifrar(rs.getString("nombre_proveedor")));
                m.put("creadoEn", rs.getTimestamp("creado_en")); m.put("fechaEsperada", rs.getDate("fecha_esperada"));
                m.put("nombreEstado", rs.getString("nombre_estado")); m.put("total", rs.getBigDecimal("total"));
                m.put("detalles", detallesCompra(con, id)); filas.add(m);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return filas;
    }

    private List<Map<String, Object>> detallesCompra(Connection con, int compraId) throws SQLException {
        List<Map<String, Object>> detalles = new ArrayList<>();
        String sql = "SELECT dc.ingrediente_id,i.nombre,dc.cantidad,dc.precio_unitario,dc.subtotal FROM detalle_compra dc "
                + "LEFT JOIN ingrediente i ON i.ingrediente_id=dc.ingrediente_id WHERE dc.compra_id=? ORDER BY dc.detalle_compra_id";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, compraId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> d = new LinkedHashMap<>(); d.put("ingredienteId", rs.getInt("ingrediente_id"));
                    d.put("nombreIngrediente", rs.getString("nombre")); d.put("cantidad", rs.getBigDecimal("cantidad"));
                    d.put("precioUnitario", rs.getBigDecimal("precio_unitario")); d.put("subtotal", rs.getBigDecimal("subtotal")); detalles.add(d);
                }
            }
        }
        return detalles;
    }

    public Map<String, Object> obtenerCompra(int id) {
        return listarCompras().stream().filter(c -> ((Number) c.get("compraId")).intValue() == id).findFirst().orElse(null);
    }

    public boolean cambiarEstadoCompra(int id, String estado) {
        String sql = "UPDATE compra SET estado_compra_id=(SELECT estado_compra_id FROM estado_compra WHERE lower(nombre_estado)=lower(?) LIMIT 1) WHERE compra_id=? AND EXISTS (SELECT 1 FROM estado_compra WHERE lower(nombre_estado)=lower(?))";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, estado); ps.setInt(2, id); ps.setString(3, estado); return ps.executeUpdate() == 1;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean recibirCompra(int id, List<Map<String, Object>> lotes) {
        String sqlDetalle = "SELECT dc.ingrediente_id,dc.cantidad,i.unidad_medida_id FROM detalle_compra dc JOIN ingrediente i ON i.ingrediente_id=dc.ingrediente_id WHERE dc.compra_id=?";
        String sqlLote = "INSERT INTO lote_inventario (lote_id,ingrediente_id,numero_lote,cantidad,unidad_medida_id,fecha_caducidad,creado_en) VALUES (?,?,?,?,?,?,NOW())";
        Connection con = null;
        try {
            con = Conexion.getConexion(); con.setAutoCommit(false);
            try (PreparedStatement ds = con.prepareStatement(sqlDetalle)) {
                ds.setInt(1, id);
                try (ResultSet rs = ds.executeQuery()) {
                    while (rs.next()) {
                        int ingredienteId = rs.getInt("ingrediente_id");
                        Map<String, Object> lote = lotes.stream().filter(l -> numero(l.get("ingredienteId")) == ingredienteId).findFirst().orElse(null);
                        if (lote == null) throw new SQLException("Falta lote de recepción para ingrediente " + ingredienteId);
                        try (PreparedStatement ps = con.prepareStatement(sqlLote)) {
                            ps.setInt(1, IdManual.siguiente(con, "lote_inventario", "lote_id")); ps.setInt(2, ingredienteId); ps.setString(3, String.valueOf(lote.get("numeroLote")));
                            ps.setBigDecimal(4, rs.getBigDecimal("cantidad")); ps.setInt(5, rs.getInt("unidad_medida_id"));
                            Object fecha = lote.get("fechaCaducidad");
                            ps.setDate(6, fecha == null || String.valueOf(fecha).isBlank() ? null : Date.valueOf(String.valueOf(fecha)));
                            ps.executeUpdate();
                        }
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement("UPDATE compra SET estado_compra_id=(SELECT estado_compra_id FROM estado_compra WHERE lower(nombre_estado)='recibida' LIMIT 1) WHERE compra_id=?")) {
                ps.setInt(1, id); if (ps.executeUpdate() != 1) throw new SQLException("Compra no encontrada.");
            }
            con.commit(); return true;
        } catch (SQLException e) {
            if (con != null) try { con.rollback(); } catch (SQLException ignored) { }
            e.printStackTrace(); return false;
        } finally { if (con != null) try { con.setAutoCommit(true); con.close(); } catch (SQLException ignored) { } }
    }

    private int numero(Object n) {
        if (n instanceof Number) return ((Number) n).intValue();
        try { return Integer.parseInt(String.valueOf(n)); } catch (NumberFormatException e) { return -1; }
    }

    public boolean insertarPedido(Pedido p) {
        String sql = "INSERT INTO pedido (pedido_id,cliente_id, empleado_id, estado_pedido_id, prioridad_id, fecha_pedido, fecha_entrega_programada) VALUES (?, ?, ?, ?, ?, NOW(), ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false); int id = IdManual.siguiente(con, "pedido", "pedido_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setInt(2, p.getClienteId()); ps.setInt(3, p.getEmpleadoId());
                ps.setInt(4, p.getEstadoPedidoId()); ps.setInt(5, p.getPrioridadId()); ps.setTimestamp(6, p.getFechaEntregaProgramada());
                if (ps.executeUpdate() != 1) throw new SQLException("Order insert failed.");
            }
            con.commit(); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean insertarEnvio(Envio env) {
        String sql = "INSERT INTO envio (envio_id,pedido_id, direccion_id, empleado_id, costo_envio, fecha_salida, notas) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false); int id = IdManual.siguiente(con, "envio", "envio_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setInt(2, env.getPedidoId()); ps.setInt(3, env.getDireccionId());
                ps.setObject(4, env.getEmpleadoId(), Types.INTEGER); ps.setBigDecimal(5, env.getCostoEnvio());
                ps.setTimestamp(6, env.getFechaSalida()); ps.setString(7, env.getNotas());
                if (ps.executeUpdate() != 1) throw new SQLException("Shipment insert failed.");
            }
            con.commit(); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean registrarPagoVenta(PagoVenta pv) {
        String sql = "INSERT INTO pago_venta (pago_venta_id,venta_id, metodo_pago_id, monto, pagado_en, registrado_por) VALUES (?, ?, ?, ?, NOW(), ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false); int id = IdManual.siguiente(con, "pago_venta", "pago_venta_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setObject(2, pv.getVentaId(), Types.INTEGER);
                ps.setObject(3, pv.getMetodoPagoId(), Types.INTEGER); ps.setBigDecimal(4, pv.getMonto());
                ps.setObject(5, pv.getRegistradoPor(), Types.INTEGER);
                if (ps.executeUpdate() != 1) throw new SQLException("Payment insert failed.");
            }
            con.commit(); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean registrarAnticipo(Anticipo a) {
        String sql = "INSERT INTO anticipo (anticipo_id,venta_id, cliente_id, monto_anticipo, monto_restante, fecha_registro, fecha_limite, estado_anticipo_id, metodo_pago_id) VALUES (?, ?, ?, ?, ?, NOW(), ?, ?, ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false); int id = IdManual.siguiente(con, "anticipo", "anticipo_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setObject(2, a.getVentaId(), Types.INTEGER); ps.setObject(3, a.getClienteId(), Types.INTEGER);
                ps.setBigDecimal(4, a.getMontoAnticipo()); ps.setBigDecimal(5, a.getMontoRestante()); ps.setTimestamp(6, a.getFechaLimite());
                ps.setObject(7, a.getEstadoAnticipoId(), Types.INTEGER); ps.setObject(8, a.getMetodoPagoId(), Types.INTEGER);
                if (ps.executeUpdate() != 1) throw new SQLException("Advance payment insert failed.");
            }
            con.commit(); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean agendarEvento(Agenda ag) {
        String sql = "INSERT INTO agenda (agenda_id,venta_id, fecha_programada, responsable_empleado_id, estado_agenda_id, notas) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false); int id = IdManual.siguiente(con, "agenda", "agenda_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setObject(2, ag.getVentaId(), Types.INTEGER); ps.setTimestamp(3, ag.getFechaProgramada());
                ps.setObject(4, ag.getResponsableEmpleadoId(), Types.INTEGER); ps.setObject(5, ag.getEstadoAgendaId(), Types.INTEGER); ps.setString(6, ag.getNotas());
                if (ps.executeUpdate() != 1) throw new SQLException("Agenda insert failed.");
            }
            con.commit(); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public List<Agenda> listarAgenda() {
        List<Agenda> lista = new ArrayList<>();
        try (Connection con = Conexion.getConexion();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM agenda ORDER BY fecha_programada ASC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Agenda ag = new Agenda();
                ag.setAgendaId(rs.getInt("agenda_id"));
                ag.setVentaId((Integer) rs.getObject("venta_id"));
                ag.setFechaProgramada(rs.getTimestamp("fecha_programada"));
                ag.setResponsableEmpleadoId((Integer) rs.getObject("responsable_empleado_id"));
                ag.setEstadoAgendaId((Integer) rs.getObject("estado_agenda_id"));
                ag.setNotas(rs.getString("notas"));
                lista.add(ag);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return lista;
    }
}
