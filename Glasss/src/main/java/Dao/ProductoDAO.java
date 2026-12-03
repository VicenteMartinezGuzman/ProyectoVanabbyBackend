package Dao;

import ConexionDB.Conexion;
import ConexionDB.IdManual;
import Modelos.InventarioProducto;
import Modelos.Producto;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** Acceso al catálogo de productos consumido por el frontend. */
public class ProductoDAO {

    private static Producto leer(ResultSet rs) throws SQLException {
        Producto p = new Producto();
        p.setProductoId(rs.getInt("producto_id"));
        p.setSku(rs.getString("sku"));
        p.setNombre(rs.getString("nombre"));
        p.setDescripcion(rs.getString("descripcion"));
        p.setImagen(rs.getString("imagen"));
        p.setCategoriaId((Integer) rs.getObject("categoria_id"));
        p.setPrecio(rs.getBigDecimal("precio"));
        p.setTiempoPreparacionMin((Integer) rs.getObject("tiempo_preparacion_min"));
        p.setCreadoEn(rs.getTimestamp("creado_en"));
        Object inventarioId = rs.getObject("inv_producto_id");
        if (inventarioId != null) {
            InventarioProducto inventario = new InventarioProducto();
            inventario.setInvProductoId(((Number) inventarioId).intValue());
            inventario.setProductoId(p.getProductoId());
            inventario.setStockDisponible(rs.getInt("stock_disponible"));
            inventario.setStockMinimo(rs.getInt("stock_minimo"));
            inventario.setActualizadoEn(rs.getTimestamp("inventario_actualizado_en"));
            p.setInventario_producto(inventario);
        }
        return p;
    }

    public List<Producto> listar() {
        List<Producto> productos = new ArrayList<>();
        String sql = "SELECT p.producto_id, p.sku, p.nombre, p.descripcion, p.imagen, p.categoria_id, p.precio, "
                + "p.tiempo_preparacion_min, p.creado_en, ip.inv_producto_id, ip.stock_disponible, ip.stock_minimo, "
                + "ip.actualizado_en AS inventario_actualizado_en "
                + "FROM producto p LEFT JOIN inventario_producto ip ON ip.producto_id=p.producto_id ORDER BY p.producto_id";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) productos.add(leer(rs));
        } catch (SQLException e) { e.printStackTrace(); }
        return productos;
    }

    public Producto insertar(Producto p) {
        String sql = "INSERT INTO producto (producto_id, sku, nombre, descripcion, imagen, categoria_id, precio, tiempo_preparacion_min, creado_en) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW()) RETURNING creado_en";
        String sqlInventario = "INSERT INTO inventario_producto (inv_producto_id,producto_id,stock_disponible,stock_minimo,actualizado_en) VALUES (?,?,0,0,NOW())";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            try {
                int id = IdManual.siguiente(con, "producto", "producto_id");
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, id); ps.setString(2, p.getSku()); ps.setString(3, p.getNombre()); ps.setString(4, p.getDescripcion()); ps.setString(5, p.getImagen());
                    ps.setObject(6, p.getCategoriaId(), Types.INTEGER); ps.setBigDecimal(7, p.getPrecio()); ps.setObject(8, p.getTiempoPreparacionMin(), Types.INTEGER);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new SQLException("Product insert failed.");
                        p.setCreadoEn(rs.getTimestamp("creado_en"));
                    }
                }

                int inventarioId = IdManual.siguiente(con, "inventario_producto", "inv_producto_id");
                try (PreparedStatement ps = con.prepareStatement(sqlInventario)) {
                    ps.setInt(1, inventarioId);
                    ps.setInt(2, id);
                    if (ps.executeUpdate() != 1) throw new SQLException("Product inventory insert failed.");
                }

                con.commit();
                p.setProductoId(id);
                InventarioProducto inventario = new InventarioProducto();
                inventario.setInvProductoId(inventarioId);
                inventario.setProductoId(id);
                inventario.setStockDisponible(0);
                inventario.setStockMinimo(0);
                p.setInventario_producto(inventario);
                return p;
            } catch (SQLException e) {
                try { con.rollback(); } catch (SQLException rollbackError) { e.addSuppressed(rollbackError); }
                throw e;
            }
        } catch (SQLException e) { e.printStackTrace(); return null; }
    }

    public boolean actualizar(int id, Producto p) {
        String sql = "UPDATE producto SET sku=?, nombre=?, descripcion=?, imagen=?, categoria_id=?, precio=?, tiempo_preparacion_min=? WHERE producto_id=?";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getSku()); ps.setString(2, p.getNombre()); ps.setString(3, p.getDescripcion()); ps.setString(4, p.getImagen());
            ps.setObject(5, p.getCategoriaId(), Types.INTEGER); ps.setBigDecimal(6, p.getPrecio()); ps.setObject(7, p.getTiempoPreparacionMin(), Types.INTEGER); ps.setInt(8, id);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean eliminar(int id) {
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            try {
                try (PreparedStatement ps = con.prepareStatement("DELETE FROM inventario_producto WHERE producto_id=?")) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }
                int eliminados;
                try (PreparedStatement ps = con.prepareStatement("DELETE FROM producto WHERE producto_id=?")) {
                    ps.setInt(1, id);
                    eliminados = ps.executeUpdate();
                }
                if (eliminados != 1) {
                    con.rollback();
                    return false;
                }
                con.commit();
                return true;
            } catch (SQLException e) {
                try { con.rollback(); } catch (SQLException rollbackError) { e.addSuppressed(rollbackError); }
                throw e;
            }
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }
}
