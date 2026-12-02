/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Dao;

import ConexionDB.CifradoAES;
import ConexionDB.Conexion;
import ConexionDB.IdManual;
import Modelos.DireccionCliente;
import Modelos.DireccionEmpleado;
import Modelos.DireccionProveedor;
import Modelos.Proveedor;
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
public class DireccionYProveedorDAO {

    public List<Proveedor> listarProveedores() {
        List<Proveedor> lista = new ArrayList<>();
        try (Connection con = Conexion.getConexion();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM proveedor ORDER BY proveedor_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Proveedor p = new Proveedor();
                p.setProveedorId(rs.getInt("proveedor_id"));
                p.setNombre(CifradoAES.descifrar(rs.getString("nombre")));
                p.setContactoNombre(CifradoAES.descifrar(rs.getString("contacto_nombre")));
                p.setContactoApPaterno(CifradoAES.descifrar(rs.getString("contacto_ap_paterno")));
                p.setContactoApMaterno(CifradoAES.descifrar(rs.getString("contacto_ap_materno")));
                p.setTelefono(CifradoAES.descifrar(rs.getString("telefono")));
                p.setCorreo(CifradoAES.descifrar(rs.getString("correo")));
                p.setNotas(rs.getString("notas"));
                lista.add(p);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return lista;
    }

    public boolean insertarProveedor(Proveedor p) {
        String sql = "INSERT INTO proveedor (proveedor_id,nombre, contacto_nombre, contacto_ap_paterno, contacto_ap_materno, telefono, correo, notas) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            int id = IdManual.siguiente(con, "proveedor", "proveedor_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.setString(2, CifradoAES.cifrar(p.getNombre()));
                ps.setString(3, CifradoAES.cifrar(p.getContactoNombre()));
                ps.setString(4, CifradoAES.cifrar(p.getContactoApPaterno()));
                ps.setString(5, CifradoAES.cifrar(p.getContactoApMaterno()));
                ps.setString(6, CifradoAES.cifrar(p.getTelefono()));
                ps.setString(7, CifradoAES.cifrar(p.getCorreo()));
                ps.setString(8, p.getNotas());
                if (ps.executeUpdate() != 1) throw new SQLException("No se insertó el proveedor.");
            }
            con.commit();
            p.setProveedorId(id);
            return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean actualizarProveedor(Proveedor p) {
        String sql = "UPDATE proveedor SET nombre=?, contacto_nombre=?, telefono=?, correo=?, notas=? WHERE proveedor_id=?";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, CifradoAES.cifrar(p.getNombre())); ps.setString(2, CifradoAES.cifrar(p.getContactoNombre()));
            ps.setString(3, CifradoAES.cifrar(p.getTelefono())); ps.setString(4, CifradoAES.cifrar(p.getCorreo()));
            ps.setString(5, p.getNotas()); ps.setInt(6, p.getProveedorId());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean eliminarProveedor(int id) {
        String borrarDirecciones = "DELETE FROM direccion_proveedor WHERE proveedor_id=?";
        String borrarProveedor = "DELETE FROM proveedor WHERE proveedor_id=?";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            try {
                // Las direcciones dependen del proveedor. Borrarlas primero evita
                // que su clave foránea impida eliminar un proveedor sin compras.
                try (PreparedStatement ps = con.prepareStatement(borrarDirecciones)) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }

                int eliminados;
                try (PreparedStatement ps = con.prepareStatement(borrarProveedor)) {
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
                try {
                    con.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<DireccionProveedor> listarDireccionesProveedor(int proveedorId) {
        List<DireccionProveedor> lista = new ArrayList<>();
        String sql = "SELECT * FROM direccion_proveedor WHERE proveedor_id=? ORDER BY es_principal DESC, direccion_id";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, proveedorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DireccionProveedor d = new DireccionProveedor();
                    d.setDireccionId(rs.getInt("direccion_id")); d.setProveedorId(rs.getInt("proveedor_id"));
                    d.setAlias(CifradoAES.descifrar(rs.getString("alias"))); d.setCalle(CifradoAES.descifrar(rs.getString("calle")));
                    d.setNumero(CifradoAES.descifrar(rs.getString("numero"))); d.setColonia(CifradoAES.descifrar(rs.getString("colonia")));
                    d.setCiudad(CifradoAES.descifrar(rs.getString("ciudad"))); d.setEstadoGeo(CifradoAES.descifrar(rs.getString("estado_geo")));
                    d.setCp(CifradoAES.descifrar(rs.getString("cp"))); d.setEsPrincipal(leerEsPrincipal(rs)); lista.add(d);
                }
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return lista;
    }

    public boolean actualizarDireccionProveedor(DireccionProveedor d) {
        String sql = "UPDATE direccion_proveedor SET alias=?,calle=?,numero=?,colonia=?,ciudad=?,estado_geo=?,cp=? WHERE proveedor_id=? AND es_principal=1";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, CifradoAES.cifrar(d.getAlias())); ps.setString(2, CifradoAES.cifrar(d.getCalle()));
            ps.setString(3, CifradoAES.cifrar(d.getNumero())); ps.setString(4, CifradoAES.cifrar(d.getColonia()));
            ps.setString(5, CifradoAES.cifrar(d.getCiudad())); ps.setString(6, CifradoAES.cifrar(d.getEstadoGeo()));
            ps.setString(7, CifradoAES.cifrar(d.getCp())); ps.setInt(8, d.getProveedorId()); return ps.executeUpdate() == 1;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public List<DireccionCliente> listarDireccionesCliente(int clienteId) {
        List<DireccionCliente> lista = new ArrayList<>();
        try (Connection con = Conexion.getConexion();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM direccion_cliente WHERE cliente_id = ?")) {
            ps.setInt(1, clienteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DireccionCliente d = new DireccionCliente();
                    d.setDireccionId(rs.getInt("direccion_id"));
                    d.setClienteId(rs.getInt("cliente_id"));
                    d.setAlias(CifradoAES.descifrar(rs.getString("alias")));
                    d.setCalle(CifradoAES.descifrar(rs.getString("calle")));
                    d.setNumero(CifradoAES.descifrar(rs.getString("numero")));
                    d.setColonia(CifradoAES.descifrar(rs.getString("colonia")));
                    d.setCiudad(CifradoAES.descifrar(rs.getString("ciudad")));
                    d.setEstadoGeo(CifradoAES.descifrar(rs.getString("estado_geo")));
                    d.setCp(CifradoAES.descifrar(rs.getString("cp")));
                    d.setEsPrincipal(leerEsPrincipal(rs));
                    lista.add(d);
                }
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return lista;
    }

    public List<DireccionCliente> listarTodasDireccionesCliente() {
        List<DireccionCliente> lista = new ArrayList<>();
        String sql = "SELECT * FROM direccion_cliente ORDER BY cliente_id,es_principal DESC,direccion_id";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                DireccionCliente d = new DireccionCliente(); d.setDireccionId(rs.getInt("direccion_id")); d.setClienteId(rs.getInt("cliente_id"));
                d.setAlias(CifradoAES.descifrar(rs.getString("alias"))); d.setCalle(CifradoAES.descifrar(rs.getString("calle")));
                d.setNumero(CifradoAES.descifrar(rs.getString("numero"))); d.setColonia(CifradoAES.descifrar(rs.getString("colonia")));
                d.setCiudad(CifradoAES.descifrar(rs.getString("ciudad"))); d.setEstadoGeo(CifradoAES.descifrar(rs.getString("estado_geo")));
                d.setCp(CifradoAES.descifrar(rs.getString("cp"))); d.setEsPrincipal(leerEsPrincipal(rs)); lista.add(d);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return lista;
    }

    public boolean insertarDireccionCliente(DireccionCliente d) {
        String sql = "INSERT INTO direccion_cliente (direccion_id,cliente_id, alias, calle, numero, colonia, ciudad, estado_geo, cp, es_principal) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            int id = IdManual.siguiente(con, "direccion_cliente", "direccion_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setInt(2, d.getClienteId());
                ps.setString(3, CifradoAES.cifrar(d.getAlias()));
                ps.setString(4, CifradoAES.cifrar(d.getCalle()));
                ps.setString(5, CifradoAES.cifrar(d.getNumero()));
                ps.setString(6, CifradoAES.cifrar(d.getColonia()));
                ps.setString(7, CifradoAES.cifrar(d.getCiudad()));
                ps.setString(8, CifradoAES.cifrar(d.getEstadoGeo()));
                ps.setString(9, CifradoAES.cifrar(d.getCp()));
                ps.setObject(10, d.getEsPrincipal(), Types.SMALLINT);
                if (ps.executeUpdate() != 1) throw new SQLException("No se insertó la dirección del cliente.");
            }
            con.commit(); d.setDireccionId(id); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean actualizarDireccionCliente(DireccionCliente d) {
        String sql = "UPDATE direccion_cliente SET alias=?, calle=?, numero=?, colonia=?, ciudad=?, estado_geo=?, cp=?, es_principal=? WHERE direccion_id=? AND cliente_id=?";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, CifradoAES.cifrar(d.getAlias()));
            ps.setString(2, CifradoAES.cifrar(d.getCalle()));
            ps.setString(3, CifradoAES.cifrar(d.getNumero()));
            ps.setString(4, CifradoAES.cifrar(d.getColonia()));
            ps.setString(5, CifradoAES.cifrar(d.getCiudad()));
            ps.setString(6, CifradoAES.cifrar(d.getEstadoGeo()));
            ps.setString(7, CifradoAES.cifrar(d.getCp()));
            ps.setObject(8, d.getEsPrincipal(), Types.SMALLINT);
            ps.setInt(9, d.getDireccionId());
            ps.setInt(10, d.getClienteId());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean insertarDireccionEmpleado(DireccionEmpleado d) {
        String sql = "INSERT INTO direccion_empleado (direccion_id,empleado_id, alias, calle, numero, colonia, ciudad, estado_geo, cp, es_principal) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            int id = IdManual.siguiente(con, "direccion_empleado", "direccion_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setInt(2, d.getEmpleadoId());
                ps.setString(3, CifradoAES.cifrar(d.getAlias())); ps.setString(4, CifradoAES.cifrar(d.getCalle()));
                ps.setString(5, CifradoAES.cifrar(d.getNumero())); ps.setString(6, CifradoAES.cifrar(d.getColonia()));
                ps.setString(7, CifradoAES.cifrar(d.getCiudad())); ps.setString(8, CifradoAES.cifrar(d.getEstadoGeo()));
                ps.setString(9, CifradoAES.cifrar(d.getCp())); ps.setObject(10, d.getEsPrincipal(), Types.SMALLINT);
                if (ps.executeUpdate() != 1) throw new SQLException("No se insertó la dirección del empleado.");
            }
            con.commit(); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    public boolean insertarDireccionProveedor(DireccionProveedor d) {
        String sql = "INSERT INTO direccion_proveedor (direccion_id,proveedor_id, alias, calle, numero, colonia, ciudad, estado_geo, cp, es_principal) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            int id = IdManual.siguiente(con, "direccion_proveedor", "direccion_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id); ps.setInt(2, d.getProveedorId());
                ps.setString(3, CifradoAES.cifrar(d.getAlias())); ps.setString(4, CifradoAES.cifrar(d.getCalle()));
                ps.setString(5, CifradoAES.cifrar(d.getNumero())); ps.setString(6, CifradoAES.cifrar(d.getColonia()));
                ps.setString(7, CifradoAES.cifrar(d.getCiudad())); ps.setString(8, CifradoAES.cifrar(d.getEstadoGeo()));
                ps.setString(9, CifradoAES.cifrar(d.getCp())); ps.setObject(10, d.getEsPrincipal(), Types.SMALLINT);
                if (ps.executeUpdate() != 1) throw new SQLException("No se insertó la dirección del proveedor.");
            }
            con.commit(); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }

    /** Lee es_principal sin asumir el tipo Java concreto elegido por el driver JDBC. */
    private Short leerEsPrincipal(ResultSet rs) throws SQLException {
        Object valor = rs.getObject("es_principal");
        if (valor == null) return null;
        if (valor instanceof Number numero) return numero.shortValue();
        if (valor instanceof Boolean booleano) return (short) (booleano ? 1 : 0);
        if (valor instanceof String texto) {
            String normalizado = texto.trim();
            if (normalizado.equalsIgnoreCase("true") || normalizado.equalsIgnoreCase("t")) return (short) 1;
            if (normalizado.equalsIgnoreCase("false") || normalizado.equalsIgnoreCase("f")) return (short) 0;
            try {
                return Short.valueOf(normalizado);
            } catch (NumberFormatException e) {
                throw new SQLException("Valor no reconocido en es_principal.", e);
            }
        }
        throw new SQLException("Tipo JDBC no reconocido para es_principal: " + valor.getClass().getName());
    }
}
