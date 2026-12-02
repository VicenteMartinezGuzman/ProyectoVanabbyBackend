/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Dao;
import ConexionDB.CifradoAES;
import ConexionDB.Conexion;
import ConexionDB.IdManual;
import Modelos.Empleado;
import Seguridad.PasswordHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 *
 * @author vicen
 */
public class EmpleadoDAO {

    public List<Empleado> listar() {
        List<Empleado> lista = new ArrayList<>();
        String sql = "SELECT empleado_id, nombre_usuario, nombre, ap_paterno, ap_materno, rol_id, bloqueado, intentos_fallidos, ultimo_intento, creado_en FROM empleado ORDER BY empleado_id";

        try (Connection con = Conexion.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Empleado e = new Empleado();
                e.setEmpleadoId(rs.getInt("empleado_id"));
                e.setNombreUsuario(CifradoAES.descifrar(rs.getString("nombre_usuario")));
                e.setNombre(CifradoAES.descifrar(rs.getString("nombre")));
                e.setApPaterno(CifradoAES.descifrar(rs.getString("ap_paterno")));
                e.setApMaterno(CifradoAES.descifrar(rs.getString("ap_materno")));
                e.setRolId((Integer) rs.getObject("rol_id"));
                e.setBloqueado((Short)rs.getShort("bloqueado"));
                e.setIntentosFallidos((Integer) rs.getObject("intentos_fallidos"));
                e.setUltimoIntento(rs.getTimestamp("ultimo_intento"));
                e.setCreadoEn(rs.getTimestamp("creado_en"));
                lista.add(e);
            }
        } catch (SQLException e) { e.printStackTrace(); }
        return lista;
    }

    public static boolean insertar(Empleado emp) {
        String sql = "INSERT INTO empleado (empleado_id, nombre_usuario, clave_hash, nombre, ap_paterno, ap_materno, rol_id, bloqueado, intentos_fallidos, creado_en) VALUES (?,?,?,?,?,?,?,0,0,NOW())";
        try (Connection con = Conexion.getConexion()) {
            con.setAutoCommit(false);
            int id = emp.getEmpleadoId() > 0 ? emp.getEmpleadoId() : IdManual.siguiente(con, "empleado", "empleado_id");
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id);
                ps.setString(2, CifradoAES.cifrar(emp.getNombreUsuario()));
                ps.setString(3, CifradoAES.cifrar(PasswordHasher.hash(emp.getClaveHash())));
                ps.setString(4, CifradoAES.cifrar(emp.getNombre()));
                ps.setString(5, CifradoAES.cifrar(emp.getApPaterno()));
                ps.setString(6, CifradoAES.cifrar(emp.getApMaterno()));
                ps.setInt(7, emp.getRolId());
                if (ps.executeUpdate() != 1) throw new SQLException("Employee insert failed.");
            }
            con.commit(); emp.setEmpleadoId(id); return true;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }
    
    
    
    

    public Empleado buscarPorUsuario(String usuario) {
        if (usuario == null) return null;
        String usuarioBuscado = usuario.trim();
        String sql = "SELECT empleado_id, nombre_usuario, clave_hash, nombre, rol_id, bloqueado, intentos_fallidos FROM empleado";

        try (Connection con = Conexion.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                String nombreDescifrado = CifradoAES.descifrar(rs.getString("nombre_usuario"));
                if (nombreDescifrado != null && nombreDescifrado.trim().equals(usuarioBuscado)) {
                    Empleado e = new Empleado();
                    e.setEmpleadoId(rs.getInt("empleado_id"));
                    e.setNombreUsuario(nombreDescifrado);
                    e.setClaveHash(CifradoAES.descifrar(rs.getString("clave_hash")));
                    e.setNombre(CifradoAES.descifrar(rs.getString("nombre")));
                    e.setRolId((Integer) rs.getObject("rol_id"));
                    e.setBloqueado(rs.getShort("bloqueado"));
                    e.setIntentosFallidos((Integer) rs.getObject("intentos_fallidos"));
                    return e;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public boolean actualizarClaveHash(int empleadoId, String hash) {
        String sql = "UPDATE empleado SET clave_hash=? WHERE empleado_id=?";
        try (Connection con = Conexion.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, CifradoAES.cifrar(hash)); ps.setInt(2, empleadoId); return ps.executeUpdate() == 1;
        } catch (SQLException e) { e.printStackTrace(); return false; }
    }
   
   
        
}

