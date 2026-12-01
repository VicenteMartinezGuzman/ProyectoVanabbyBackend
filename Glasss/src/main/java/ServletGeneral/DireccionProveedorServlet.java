/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package ServletGeneral;

import Dao.DireccionYProveedorDAO;
import Modelos.DireccionCliente;
import Modelos.DireccionEmpleado;
import Modelos.DireccionProveedor;
import Modelos.Proveedor;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 *
 * @author vicen
 */
@WebServlet(urlPatterns = {"/api/directorio/*"})
public class DireccionProveedorServlet extends BaseServlet {

    private final DireccionYProveedorDAO dao = new DireccionYProveedorDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo();
        if ("/proveedores".equals(ruta)) {
            List<Map<String, Object>> filas = new ArrayList<>();
            for (Proveedor p : dao.listarProveedores()) filas.add(proveedorJson(p, direccionPrincipal(p.getProveedorId())));
            enviarJson(res, 200, filas);
        } else if ("/direcciones-cliente".equals(ruta)) {
            String id = req.getParameter("clienteId");
            if (id == null) {
                enviarMensaje(res, 400, false, "Falta clienteId.");
                return;
            }
            enviarJson(res, 200, dao.listarDireccionesCliente(Integer.parseInt(id)));
        } else {
            enviarMensaje(res, 404, false, "Ruta no encontrada.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo();
        boolean ok;
        switch (ruta != null ? ruta : "") {
            case "/proveedores" -> {
                JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
                Proveedor p = proveedorDesde(body);
                ok = p.getNombre() != null && !p.getNombre().isBlank() && dao.insertarProveedor(p);
                if (!ok) enviarMensaje(res, p.getNombre() == null || p.getNombre().isBlank() ? 400 : 500, false, "No se pudo guardar el proveedor.");
                else {
                    DireccionProveedor d = direccionDesde(body, p.getProveedorId());
                    if (d != null && !dao.insertarDireccionProveedor(d)) { enviarMensaje(res, 500, false, "Proveedor guardado; no se pudo guardar su dirección."); return; }
                    enviarJson(res, 201, proveedorJson(p, d));
                }
            }
            case "/direcciones-cliente" -> {
                ok = dao.insertarDireccionCliente(gson.fromJson(req.getReader(), DireccionCliente.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Dirección de cliente guardada." : "Error al guardar dirección.");
            }
            case "/direcciones-empleado" -> {
                ok = dao.insertarDireccionEmpleado(gson.fromJson(req.getReader(), DireccionEmpleado.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Dirección de empleado guardada." : "Error al guardar dirección.");
            }
            case "/direcciones-proveedor" -> {
                ok = dao.insertarDireccionProveedor(gson.fromJson(req.getReader(), DireccionProveedor.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Dirección de proveedor guardada." : "Error al guardar dirección.");
            }
            default -> enviarMensaje(res, 404, false, "Ruta no válida.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo();
        if (ruta == null || !ruta.startsWith("/proveedores/")) { enviarMensaje(res, 404, false, "Ruta no encontrada."); return; }
        int id;
        try { id = Integer.parseInt(ruta.substring("/proveedores/".length())); }
        catch (NumberFormatException e) { enviarMensaje(res, 400, false, "ID de proveedor inválido."); return; }
        JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
        Proveedor p = proveedorDesde(body); p.setProveedorId(id);
        if (p.getNombre() == null || p.getNombre().isBlank()) { enviarMensaje(res, 400, false, "El nombre del proveedor es obligatorio."); return; }
        if (!dao.actualizarProveedor(p)) { enviarMensaje(res, 404, false, "Proveedor no encontrado."); return; }
        DireccionProveedor d = direccionDesde(body, id);
        if (d != null && !dao.actualizarDireccionProveedor(d) && !dao.insertarDireccionProveedor(d)) { enviarMensaje(res, 500, false, "Proveedor actualizado; no se pudo guardar su dirección."); return; }
        enviarJson(res, 200, proveedorJson(p, d == null ? direccionPrincipal(id) : d));
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo();
        if (ruta == null || !ruta.startsWith("/proveedores/")) { enviarMensaje(res, 400, false, "Indica el ID del proveedor en la URL."); return; }
        try {
            int id = Integer.parseInt(ruta.substring("/proveedores/".length()));
            if (dao.eliminarProveedor(id)) enviarMensaje(res, 200, true, "Proveedor eliminado.");
            else enviarMensaje(res, 409, false, "No se pudo eliminar el proveedor; puede tener compras asociadas.");
        } catch (NumberFormatException e) { enviarMensaje(res, 400, false, "ID de proveedor inválido."); }
    }

    private Proveedor proveedorDesde(JsonObject b) {
        Proveedor p = new Proveedor(); p.setNombre(texto(b, "nombre")); p.setContactoNombre(texto(b, "contactoNombre"));
        p.setTelefono(texto(b, "telefono")); p.setCorreo(texto(b, "correo")); p.setNotas(texto(b, "notas")); return p;
    }

    private DireccionProveedor direccionDesde(JsonObject b, int proveedorId) {
        String calle = texto(b, "calle"); if (calle == null || calle.isBlank()) return null;
        DireccionProveedor d = new DireccionProveedor(); d.setProveedorId(proveedorId); d.setAlias("Principal");
        d.setCalle(calle); d.setNumero(texto(b, "numero")); d.setColonia(texto(b, "colonia"));
        d.setCiudad(texto(b, "ciudad")); d.setEstadoGeo(texto(b, "estadoGeo")); d.setCp(texto(b, "cp")); d.setEsPrincipal((short) 1); return d;
    }

    private String texto(JsonObject b, String key) { return !b.has(key) || b.get(key).isJsonNull() ? null : b.get(key).getAsString(); }

    private DireccionProveedor direccionPrincipal(int id) {
        List<DireccionProveedor> ds = dao.listarDireccionesProveedor(id); return ds.isEmpty() ? null : ds.get(0);
    }

    private Map<String, Object> proveedorJson(Proveedor p, DireccionProveedor d) {
        Map<String, Object> m = new LinkedHashMap<>(); m.put("proveedorId", p.getProveedorId()); m.put("nombre", p.getNombre());
        m.put("contactoNombre", p.getContactoNombre()); m.put("telefono", p.getTelefono()); m.put("correo", p.getCorreo()); m.put("notas", p.getNotas());
        m.put("calle", d == null ? null : d.getCalle()); m.put("numero", d == null ? null : d.getNumero());
        m.put("colonia", d == null ? null : d.getColonia()); m.put("ciudad", d == null ? null : d.getCiudad());
        m.put("estadoGeo", d == null ? null : d.getEstadoGeo()); m.put("cp", d == null ? null : d.getCp()); return m;
    }
}
