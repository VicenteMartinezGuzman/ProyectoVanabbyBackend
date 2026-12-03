/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Dao;
import ConexionDB.CifradoAES;
import ConexionDB.Conexion;
import ConexionDB.IdManual;
import Modelos.Cliente;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author vicen
 */
public class ClienteDAO {

    public enum ResultadoEliminacion {
        ELIMINADO,
        NO_ENCONTRADO,
        RELACIONADO,
        ERROR
    }

    public List<Cliente> listar() {
        List<Cliente> lista = new ArrayList<>();
        String sql = "SELECT * FROM cliente ORDER BY cliente_id ASC";

        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Cliente c = new Cliente();
                c.setClienteId(rs.getInt("cliente_id"));
                c.setNombre(CifradoAES.descifrar(rs.getString("nombre")));
                c.setApPaterno(CifradoAES.descifrar(rs.getString("ap_paterno")));
                c.setApMaterno(CifradoAES.descifrar(rs.getString("ap_materno")));
                c.setTelefono(CifradoAES.descifrar(rs.getString("telefono")));
                c.setCorreo(CifradoAES.descifrar(rs.getString("correo")));
                c.setCreadoEn(rs.getTimestamp("creado_en"));
                lista.add(c);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public boolean insertar(Cliente c) {
        String sql = "INSERT INTO cliente (cliente_id, nombre, ap_paterno, ap_materno, telefono, correo, creado_en) VALUES (?, ?, ?, ?, ?, ?, NOW())";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            int id = IdManual.siguiente(con, "cliente", "cliente_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.setString(2, CifradoAES.cifrar(c.getNombre()));
                ps.setString(3, CifradoAES.cifrar(c.getApPaterno()));
                ps.setString(4, CifradoAES.cifrar(c.getApMaterno()));
                ps.setString(5, CifradoAES.cifrar(c.getTelefono()));
                ps.setString(6, CifradoAES.cifrar(c.getCorreo()));
                if (ps.executeUpdate() != 1) throw new SQLException("No se insertó el cliente.");
            }
            con.commit();
            c.setClienteId(id);
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean actualizar(Cliente c) {
        String sql = "UPDATE cliente SET nombre=?, ap_paterno=?, ap_materno=?, telefono=?, correo=? WHERE cliente_id=?";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, CifradoAES.cifrar(c.getNombre()));
            ps.setString(2, CifradoAES.cifrar(c.getApPaterno()));
            ps.setString(3, CifradoAES.cifrar(c.getApMaterno()));
            ps.setString(4, CifradoAES.cifrar(c.getTelefono()));
            ps.setString(5, CifradoAES.cifrar(c.getCorreo()));
            ps.setInt(6, c.getClienteId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    
    //DOPATCH
    public boolean actualizarParcial(int id, String telefono, String correo) {
        String sql = "UPDATE cliente SET "
                + "telefono = COALESCE(?, telefono), "
                + "correo = COALESCE(?, correo) "
                + "WHERE cliente_id = ?";

        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, CifradoAES.cifrar(telefono));
            ps.setString(2, CifradoAES.cifrar(correo));
            ps.setInt(3, id);

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public ResultadoEliminacion eliminar(int id) {
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            try {
                // Retirar primero las direcciones dependientes; si el cliente tiene
                // pedidos/ventas asociados, el DELETE del cliente fallará y se revierte todo.
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM direccion_cliente WHERE cliente_id=?")) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }

                int eliminados;
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM cliente WHERE cliente_id=?")) {
                    ps.setInt(1, id);
                    eliminados = ps.executeUpdate();
                }

                if (eliminados == 0) {
                    con.rollback();
                    return ResultadoEliminacion.NO_ENCONTRADO;
                }

                con.commit();
                return ResultadoEliminacion.ELIMINADO;
            } catch (SQLException e) {
                try { con.rollback(); } catch (SQLException rollbackError) { e.addSuppressed(rollbackError); }
                if ("23503".equals(e.getSQLState())) {
                    e.printStackTrace();
                    return ResultadoEliminacion.RELACIONADO;
                }
                throw e;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return ResultadoEliminacion.ERROR;
        }
    }
}
