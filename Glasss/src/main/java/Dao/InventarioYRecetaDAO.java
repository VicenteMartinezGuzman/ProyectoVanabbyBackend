/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Dao;

import ConexionDB.Conexion;
import ConexionDB.IdManual;
import Modelos.Ingrediente;
import Modelos.InventarioProducto;
import Modelos.LoteInventario;
import Modelos.PasoReceta;
import Modelos.Receta;
import Modelos.RecetaIngrediente;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author vicen
 */
public class InventarioYRecetaDAO {

    public List<Ingrediente> listarIngredientes() {
        List<Ingrediente> lista = new ArrayList<>();
        String sql = "SELECT i.*, COALESCE(SUM(l.cantidad), 0) AS existencia, MIN(l.fecha_caducidad) AS proxima_caducidad "
                + "FROM ingrediente i LEFT JOIN lote_inventario l ON l.ingrediente_id=i.ingrediente_id "
                + "GROUP BY i.ingrediente_id ORDER BY i.ingrediente_id";
        try (Connection con = Conexion.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Ingrediente i = new Ingrediente();
                i.setIngredienteId(rs.getInt("ingrediente_id"));
                i.setNombre(rs.getString("nombre"));
                i.setUnidadMedidaId(rs.getInt("unidad_medida_id"));
                i.setCostoPorUnidad(rs.getBigDecimal("costo_por_unidad"));
                i.setExistencia(rs.getBigDecimal("existencia"));
                i.setStockMinimo(rs.getBigDecimal("stock_minimo"));
                i.setCategoria(rs.getString("categoria"));
                i.setProximaCaducidad(rs.getDate("proxima_caducidad"));
                lista.add(i);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return lista;
    }

    public Ingrediente buscarIngrediente(int id) {
        return listarIngredientes().stream().filter(i -> i.getIngredienteId() == id).findFirst().orElse(null);
    }

    public Ingrediente insertarIngrediente(Ingrediente i) {
        String sql = "INSERT INTO ingrediente (ingrediente_id,nombre, unidad_medida_id, costo_por_unidad, categoria, stock_minimo) VALUES (?, ?, ?, ?, ?, ?) RETURNING ingrediente_id";
        Connection con = null;
        try {
            con = Conexion.getConexion(); con.setAutoCommit(false);
            int id = IdManual.siguiente(con, "ingrediente", "ingrediente_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setString(2, i.getNombre()); ps.setInt(3, i.getUnidadMedidaId()); ps.setBigDecimal(4, i.getCostoPorUnidad());
                ps.setString(5, i.getCategoria()); ps.setBigDecimal(6, i.getStockMinimo() == null ? java.math.BigDecimal.ZERO : i.getStockMinimo());
                try (ResultSet rs = ps.executeQuery()) { if (!rs.next()) throw new SQLException("No se generó ingrediente."); i.setIngredienteId(rs.getInt("ingrediente_id")); }
            }
            ajustarExistencia(con, i, i.getExistencia() == null ? java.math.BigDecimal.ZERO : i.getExistencia());
            con.commit();
            // Responder con el ingrediente que acaba de guardarse. Evita marcar
            // como fallida la operación por una segunda consulta posterior al commit.
            if (i.getExistencia() == null) i.setExistencia(java.math.BigDecimal.ZERO);
            if (i.getExistencia().signum() == 0) i.setProximaCaducidad(null);
            return i;
        } catch (SQLException e) { if(con!=null)try{con.rollback();}catch(SQLException ignored){} e.printStackTrace(); return null; }
        finally { if(con!=null)try{con.setAutoCommit(true);con.close();}catch(SQLException ignored){} }
    }

    public boolean actualizarIngrediente(int id, Ingrediente i) {
        String sql = "UPDATE ingrediente SET nombre=?, unidad_medida_id=?, costo_por_unidad=?, categoria=?, stock_minimo=? WHERE ingrediente_id=?";
        Connection con=null;
        try { con=Conexion.getConexion();con.setAutoCommit(false);
            try(PreparedStatement ps=con.prepareStatement(sql)){ps.setString(1,i.getNombre());ps.setInt(2,i.getUnidadMedidaId());ps.setBigDecimal(3,i.getCostoPorUnidad());ps.setString(4,i.getCategoria());ps.setBigDecimal(5,i.getStockMinimo()==null?java.math.BigDecimal.ZERO:i.getStockMinimo());ps.setInt(6,id);if(ps.executeUpdate()!=1)throw new SQLException("Ingrediente no encontrado.");}
            if(i.getExistencia()!=null)ajustarExistencia(con,i,i.getExistencia()); con.commit(); return true;
        } catch(SQLException e){if(con!=null)try{con.rollback();}catch(SQLException ignored){}e.printStackTrace();return false;}
        finally{if(con!=null)try{con.setAutoCommit(true);con.close();}catch(SQLException ignored){}}
    }

    private void ajustarExistencia(Connection con, Ingrediente i, java.math.BigDecimal deseada) throws SQLException {
        if(deseada.signum()<0)throw new SQLException("La existencia no puede ser negativa.");
        java.math.BigDecimal actual=java.math.BigDecimal.ZERO;
        try(PreparedStatement ps=con.prepareStatement("SELECT COALESCE(SUM(cantidad),0) FROM lote_inventario WHERE ingrediente_id=?")){ps.setInt(1,i.getIngredienteId());try(ResultSet rs=ps.executeQuery()){rs.next();actual=rs.getBigDecimal(1);}}
        java.math.BigDecimal diferencia=deseada.subtract(actual);
        if(diferencia.signum()==0)return;
        if(diferencia.signum()>0){
            int loteId = IdManual.siguiente(con, "lote_inventario", "lote_id");
            String sql="INSERT INTO lote_inventario (lote_id,ingrediente_id,numero_lote,cantidad,unidad_medida_id,fecha_caducidad,creado_en) VALUES (?, ?, ?, ?, ?, ?, NOW())";
            try(PreparedStatement ps=con.prepareStatement(sql)){ps.setInt(1,loteId);ps.setInt(2,i.getIngredienteId());ps.setString(3,"AJ-"+i.getIngredienteId()+"-"+System.currentTimeMillis());ps.setBigDecimal(4,diferencia);ps.setInt(5,i.getUnidadMedidaId());ps.setDate(6,i.getProximaCaducidad());ps.executeUpdate();}
            return;
        }
        java.math.BigDecimal retirar=diferencia.abs();
        String sql="SELECT lote_id,cantidad FROM lote_inventario WHERE ingrediente_id=? ORDER BY fecha_caducidad DESC NULLS FIRST,lote_id DESC FOR UPDATE";
        try(PreparedStatement ps=con.prepareStatement(sql)){ps.setInt(1,i.getIngredienteId());try(ResultSet rs=ps.executeQuery()){
            while(rs.next()&&retirar.signum()>0){int loteId=rs.getInt("lote_id");java.math.BigDecimal cant=rs.getBigDecimal("cantidad");java.math.BigDecimal tomar=cant.min(retirar);
                if(tomar.compareTo(cant)==0){try(PreparedStatement del=con.prepareStatement("DELETE FROM lote_inventario WHERE lote_id=?")){del.setInt(1,loteId);del.executeUpdate();}}
                else{try(PreparedStatement upd=con.prepareStatement("UPDATE lote_inventario SET cantidad=cantidad-? WHERE lote_id=?")){upd.setBigDecimal(1,tomar);upd.setInt(2,loteId);upd.executeUpdate();}}
                retirar=retirar.subtract(tomar);
            }
        }}
        if(retirar.signum()>0)throw new SQLException("No se puede reducir la existencia por debajo de cero.");
    }

    public boolean eliminarIngrediente(int id) {
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement("DELETE FROM ingrediente WHERE ingrediente_id=?")) {
            ps.setInt(1, id); return ps.executeUpdate() == 1;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean registrarLote(LoteInventario l) {
        String sql = "INSERT INTO lote_inventario (lote_id,ingrediente_id, numero_lote, cantidad, unidad_medida_id, fecha_caducidad, creado_en) VALUES (?, ?, ?, ?, ?, ?, NOW())";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            int id = IdManual.siguiente(con, "lote_inventario", "lote_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setObject(2, l.getIngredienteId(), Types.INTEGER);
                ps.setString(3, l.getNumeroLote()); ps.setBigDecimal(4, l.getCantidad());
                ps.setObject(5, l.getUnidadMedidaId(), Types.INTEGER); ps.setDate(6, l.getFechaCaducidad());
                if (ps.executeUpdate() != 1) throw new SQLException("Lot insert failed.");
            }
            con.commit(); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public List<InventarioProducto> listarStockProductos() {
        List<InventarioProducto> lista = new ArrayList<>();
        String sql = "SELECT inv_producto_id,producto_id,stock_disponible,stock_minimo,actualizado_en "
                + "FROM inventario_producto ORDER BY producto_id";
        try (Connection con = Conexion.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                InventarioProducto inv = new InventarioProducto();
                inv.setInvProductoId(rs.getInt("inv_producto_id"));
                inv.setProductoId(rs.getInt("producto_id"));
                inv.setStockDisponible(rs.getInt("stock_disponible"));
                inv.setStockMinimo(rs.getInt("stock_minimo"));
                inv.setActualizadoEn(rs.getTimestamp("actualizado_en"));
                lista.add(inv);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public boolean actualizarStockProducto(InventarioProducto inv) {
        if (inv == null || inv.getProductoId() <= 0
                || inv.getStockDisponible() < 0 || inv.getStockMinimo() < 0) return false;

        String bloquearProducto = "SELECT pg_advisory_xact_lock(hashtext(?))";
        String actualizar = "UPDATE inventario_producto SET stock_disponible=?, stock_minimo=?, actualizado_en=NOW() WHERE producto_id=?";
        String insertar = "INSERT INTO inventario_producto (inv_producto_id,producto_id,stock_disponible,stock_minimo,actualizado_en) VALUES (?,?,?,?,NOW())";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            try {
                // Serializa escrituras concurrentes del mismo producto sin exigir
                // una restricción UNIQUE sobre producto_id.
                try (PreparedStatement ps = con.prepareStatement(bloquearProducto)) {
                    ps.setString(1, "glasss:inventario-producto:" + inv.getProductoId());
                    ps.execute();
                }

                int actualizados;
                try (PreparedStatement ps = con.prepareStatement(actualizar)) {
                    ps.setInt(1, inv.getStockDisponible());
                    ps.setInt(2, inv.getStockMinimo());
                    ps.setInt(3, inv.getProductoId());
                    actualizados = ps.executeUpdate();
                }

                if (actualizados == 0) {
                    int id = IdManual.siguiente(con, "inventario_producto", "inv_producto_id");
                    try (PreparedStatement ps = con.prepareStatement(insertar)) {
                        ps.setInt(1, id);
                        ps.setInt(2, inv.getProductoId());
                        ps.setInt(3, inv.getStockDisponible());
                        ps.setInt(4, inv.getStockMinimo());
                        if (ps.executeUpdate() != 1) throw new SQLException("No se insertó el inventario del producto.");
                    }
                    inv.setInvProductoId(id);
                }

                con.commit();
                return true;
            } catch (SQLException e) {
                try { con.rollback(); } catch (SQLException rollbackError) { e.addSuppressed(rollbackError); }
                throw e;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean guardarRecetaCompleta(Receta r) {
        String sqlReceta = "INSERT INTO receta (receta_id,producto_id, rendimiento, tiempo_estimado_min) VALUES (?, ?, ?, ?)";
        String sqlIng = "INSERT INTO receta_ingrediente (receta_id, ingrediente_id, cantidad) VALUES (?, ?, ?)";
        String sqlPaso = "INSERT INTO paso_receta (receta_id, numero_paso, descripcion) VALUES (?, ?, ?)";

        Connection con = null;
        try {
            con = Conexion.getConexion();
            con.setAutoCommit(false);

            int recetaId = IdManual.siguiente(con, "receta", "receta_id");
            try (PreparedStatement ps = con.prepareStatement(sqlReceta)) {
                ps.setInt(1, recetaId); ps.setObject(2, r.getProductoId(), Types.INTEGER);
                ps.setObject(3, r.getRendimiento(), Types.INTEGER); ps.setObject(4, r.getTiempoEstimadoMin(), Types.INTEGER);
                if (ps.executeUpdate() != 1) throw new SQLException("Recipe insert failed.");
            }

            if (r.getIngredientes() != null) {
                try (PreparedStatement psIng = con.prepareStatement(sqlIng)) {
                    for (RecetaIngrediente ri : r.getIngredientes()) {
                        psIng.setInt(1, recetaId);
                        psIng.setInt(2, ri.getIngredienteId());
                        psIng.setBigDecimal(3, ri.getCantidad());
                        psIng.addBatch();
                    }
                    psIng.executeBatch();
                }
            }

            if (r.getPasos() != null) {
                try (PreparedStatement psPaso = con.prepareStatement(sqlPaso)) {
                    for (PasoReceta pr : r.getPasos()) {
                        psPaso.setInt(1, recetaId);
                        psPaso.setObject(2, pr.getNumeroPaso(), Types.INTEGER);
                        psPaso.setString(3, pr.getDescripcion());
                        psPaso.addBatch();
                    }
                    psPaso.executeBatch();
                }
            }

            con.commit();
            return true;
        } catch (SQLException e) {
            if (con != null) try { con.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            e.printStackTrace();
            return false;
        } finally {
            if (con != null) try { con.setAutoCommit(true); con.close(); } catch (SQLException e) { e.printStackTrace(); }
        }
    }
}
