package ServletGeneral;

import Dao.ClienteDAO;
import Dao.DireccionYProveedorDAO;
import Modelos.Cliente;
import Modelos.DireccionCliente;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@MultipartConfig
@WebServlet(urlPatterns = {"/api/clientes", "/api/clientes/*"})
public class ClienteServlet extends BaseServlet {
    private static final String JSON_BODY_ATTRIBUTE = ClienteServlet.class.getName() + ".jsonBody";
    private final ClienteDAO dao = new ClienteDAO();
    private final DireccionYProveedorDAO direcciones = new DireccionYProveedorDAO();

    @Override protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        List<Map<String, Object>> salida = new ArrayList<>();
        for (Cliente c : dao.listar()) {
            List<Map<String, Object>> dirs = new ArrayList<>();
            List<DireccionCliente> direccionesCliente = direcciones.listarDireccionesCliente(c.getClienteId());
            DireccionCliente principal = null;
            for (DireccionCliente d : direccionesCliente) {
                dirs.add(direccionJson(d));
                if (principal == null && d.getEsPrincipal() != null && d.getEsPrincipal() == 1) principal = d;
            }
            if (principal == null && !direccionesCliente.isEmpty()) principal = direccionesCliente.get(0);

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("cliente_id", c.getClienteId()); fila.put("nombre", c.getNombre());
            fila.put("ap_paterno", c.getApPaterno()); fila.put("ap_materno", c.getApMaterno());
            fila.put("telefono", c.getTelefono()); fila.put("correo", c.getCorreo());
            fila.put("creado_en", c.getCreadoEn()); fila.put("direcciones", dirs);

            // El formulario de Pedidos consume aliases camelCase y una dirección principal plana.
            // Se conservan también las claves originales snake_case para los otros consumidores.
            fila.put("clienteId", c.getClienteId());
            fila.put("apPaterno", c.getApPaterno());
            fila.put("apMaterno", c.getApMaterno());
            fila.put("direccionId", principal == null ? null : principal.getDireccionId());
            fila.put("calle", principal == null ? null : principal.getCalle());
            fila.put("numero", principal == null ? null : principal.getNumero());
            fila.put("colonia", principal == null ? null : principal.getColonia());
            fila.put("ciudad", principal == null ? null : principal.getCiudad());
            fila.put("estadoGeo", principal == null ? null : principal.getEstadoGeo());
            fila.put("cp", principal == null ? null : principal.getCp());
            salida.add(fila);
        }
        enviarJson(res, 200, salida);
    }

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
        Cliente nuevo = leerCliente(req);
        if (!clienteValido(nuevo)) { enviarMensaje(res, 400, false, "El nombre es obligatorio."); return; }
        if (!dao.insertar(nuevo)) { enviarMensaje(res, 500, false, "Error al guardar el cliente."); return; }
        DireccionCliente d = leerDireccion(req, nuevo.getClienteId());
        if (d != null && !direcciones.insertarDireccionCliente(d)) {
            enviarJson(res, 500, Map.of("ok", false, "mensaje", "Cliente guardado; no se pudo guardar su dirección.", "id", nuevo.getClienteId()));
            return;
        }
        enviarJson(res, 201, Map.of("ok", true, "mensaje", "Cliente registrado correctamente.", "id", nuevo.getClienteId()));
    }

    @Override protected void doPut(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
        Integer id = obtenerIdDeRuta(req);
        Cliente editado = leerCliente(req);
        if (id == null || !clienteValido(editado)) { enviarMensaje(res, 400, false, "Indica el ID y el nombre del cliente."); return; }
        editado.setClienteId(id);
        if (!dao.actualizar(editado)) { enviarMensaje(res, 404, false, "No se pudo actualizar el cliente."); return; }
        DireccionCliente d = leerDireccion(req, id);
        if (d != null) {
            boolean ok = d.getDireccionId() > 0 ? direcciones.actualizarDireccionCliente(d) : direcciones.insertarDireccionCliente(d);
            if (!ok) { enviarMensaje(res, 500, false, "Cliente actualizado; no se pudo guardar su dirección."); return; }
        }
        enviarJson(res, 200, Map.of("ok", true, "mensaje", "Cliente actualizado.", "id", id));
    }

    @Override protected void doDelete(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Integer id = obtenerIdDeRuta(req);
        if (id == null) { enviarMensaje(res, 400, false, "Indica el ID en la URL (ej. /api/clientes/5)."); return; }
        switch (dao.eliminar(id)) {
            case ELIMINADO -> enviarJson(res, 200, Map.of("ok", true, "mensaje", "Cliente eliminado.", "id", id));
            case NO_ENCONTRADO -> enviarMensaje(res, 404, false, "Cliente no encontrado.");
            case RELACIONADO -> enviarMensaje(res, 409, false, "No se puede eliminar el cliente porque está relacionado con pedidos u otros registros.");
            case ERROR -> enviarMensaje(res, 500, false, "Ocurrió un error al eliminar el cliente.");
        }
    }

    @Override protected void doPatch(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Integer id = obtenerIdDeRuta(req);
        if (id == null) { enviarMensaje(res, 400, false, "Debes indicar el ID en la URL."); return; }
        Cliente parcial = gson.fromJson(req.getReader(), Cliente.class);
        if (parcial == null || (parcial.getTelefono() == null && parcial.getCorreo() == null)) {
            enviarMensaje(res, 400, false, "Envía al menos telefono o correo para actualizar."); return;
        }
        if (dao.actualizarParcial(id, parcial.getTelefono(), parcial.getCorreo())) enviarMensaje(res, 200, true, "Datos de contacto actualizados.");
        else enviarMensaje(res, 404, false, "Cliente no encontrado.");
    }

    private Cliente leerCliente(HttpServletRequest req) throws IOException, ServletException {
        if (esMultipart(req)) {
            Cliente c = new Cliente();
            c.setNombre(campo(req, "nombre")); c.setApPaterno(campo(req, "ap_paterno")); c.setApMaterno(campo(req, "ap_materno"));
            c.setTelefono(campo(req, "telefono")); c.setCorreo(campo(req, "correo"));
            Integer id = entero(campo(req, "cliente_id"));
            if (id != null) c.setClienteId(id);
            return c;
        }

        JsonObject body = jsonBody(req);
        if (body == null) return null;
        Cliente c = new Cliente();
        c.setNombre(valor(body, "nombre"));
        c.setApPaterno(valor(body, "ap_paterno", "apPaterno"));
        c.setApMaterno(valor(body, "ap_materno", "apMaterno"));
        c.setTelefono(valor(body, "telefono"));
        c.setCorreo(valor(body, "correo"));
        Integer id = entero(valor(body, "cliente_id", "clienteId"));
        if (id != null) c.setClienteId(id);
        return c;
    }

    private DireccionCliente leerDireccion(HttpServletRequest req, int clienteId) throws IOException, ServletException {
        boolean multipart = esMultipart(req);
        JsonObject body = multipart ? null : jsonBody(req);
        String calle = multipart ? campo(req, "calle") : valor(body, "calle");
        if (calle == null || calle.isBlank()) return null;
        DireccionCliente d = new DireccionCliente(); d.setClienteId(clienteId);
        d.setAlias(multipart ? campo(req, "alias") : valor(body, "alias"));
        d.setCalle(calle);
        d.setNumero(multipart ? campo(req, "numero") : valor(body, "numero"));
        d.setColonia(multipart ? campo(req, "colonia") : valor(body, "colonia"));
        d.setCiudad(multipart ? campo(req, "ciudad") : valor(body, "ciudad"));
        d.setEstadoGeo(multipart ? campo(req, "estado_geo") : valor(body, "estado_geo", "estadoGeo"));
        d.setCp(multipart ? campo(req, "cp") : valor(body, "cp"));
        String direccionId = multipart ? campo(req, "direccion_id") : valor(body, "direccion_id", "direccionId");
        Integer id = entero(direccionId);
        if (id != null) d.setDireccionId(id);
        String principal = multipart ? campo(req, "es_principal") : valor(body, "es_principal", "esPrincipal");
        try { d.setEsPrincipal(principal == null || principal.isBlank() ? (short) 1 : Short.parseShort(principal)); }
        catch (NumberFormatException e) { d.setEsPrincipal((short) 1); }
        return d;
    }

    private boolean esMultipart(HttpServletRequest req) {
        return req.getContentType() != null && req.getContentType().toLowerCase().startsWith("multipart/form-data");
    }

    private JsonObject jsonBody(HttpServletRequest req) throws IOException {
        Object cache = req.getAttribute(JSON_BODY_ATTRIBUTE);
        if (cache instanceof JsonObject json) return json;
        try {
            JsonElement element = JsonParser.parseReader(req.getReader());
            if (element == null || !element.isJsonObject()) return null;
            JsonObject json = element.getAsJsonObject();
            req.setAttribute(JSON_BODY_ATTRIBUTE, json);
            return json;
        } catch (JsonParseException e) {
            return null;
        }
    }

    private String valor(JsonObject body, String... nombres) {
        if (body == null) return null;
        for (String nombre : nombres) {
            JsonElement element = body.get(nombre);
            if (element != null && !element.isJsonNull()) return element.getAsString();
        }
        return null;
    }

    private Integer entero(String valor) {
        if (valor == null || valor.isBlank()) return null;
        try { return Integer.valueOf(valor); }
        catch (NumberFormatException e) { return null; }
    }

    private String campo(HttpServletRequest req, String nombre) throws IOException, ServletException {
        Part part = req.getPart(nombre);
        return part == null ? null : new String(part.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
    }

    private boolean clienteValido(Cliente c) { return c != null && c.getNombre() != null && !c.getNombre().isBlank(); }

    private Map<String, Object> direccionJson(DireccionCliente d) {
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("direccion_id", d.getDireccionId()); fila.put("alias", d.getAlias()); fila.put("calle", d.getCalle());
        fila.put("numero", d.getNumero()); fila.put("colonia", d.getColonia()); fila.put("ciudad", d.getCiudad());
        fila.put("estado_geo", d.getEstadoGeo()); fila.put("cp", d.getCp()); fila.put("es_principal", d.getEsPrincipal());
        return fila;
    }
}
