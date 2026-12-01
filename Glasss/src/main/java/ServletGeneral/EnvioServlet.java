package ServletGeneral;

import Dao.DireccionYProveedorDAO;
import Dao.EnvioDAO;
import Modelos.Envio;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/envios", "/api/envios/*", "/api/direcciones"})
public class EnvioServlet extends BaseServlet {
    private final EnvioDAO dao = new EnvioDAO();
    private final DireccionYProveedorDAO direccionDao = new DireccionYProveedorDAO();

    @Override protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        if ("/api/direcciones".equals(req.getServletPath())) { enviarJson(res, 200, listarOpcionesDirecciones()); return; }
        String ruta = req.getPathInfo();
        if (ruta == null || "/".equals(ruta)) enviarJson(res, 200, dao.listar());
        else enviarMensaje(res, 404, false, "Ruta de envíos no encontrada.");
    }

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Envio e = desdeJson(JsonParser.parseReader(req.getReader()).getAsJsonObject());
        if (!valido(e)) { enviarMensaje(res, 400, false, "pedido_id y direccion_id son obligatorios."); return; }
        if (dao.insertar(e)) enviarMensaje(res, 201, true, "Envío registrado.");
        else enviarMensaje(res, 409, false, "No se pudo registrar el envío; revisa las relaciones indicadas.");
    }

    @Override protected void doPut(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Integer id = obtenerIdDeRuta(req);
        if (id == null) { enviarMensaje(res, 400, false, "Indica el ID del envío en la URL."); return; }
        Envio e = desdeJson(JsonParser.parseReader(req.getReader()).getAsJsonObject());
        if (!valido(e)) { enviarMensaje(res, 400, false, "pedido_id y direccion_id son obligatorios."); return; }
        if (dao.actualizar(id, e)) enviarMensaje(res, 200, true, "Envío actualizado.");
        else enviarMensaje(res, 404, false, "Envío no encontrado.");
    }

    @Override protected void doPatch(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo(); Integer id = null;
        if (ruta != null && ruta.matches("/\\d+/estado")) try { id = Integer.parseInt(ruta.split("/")[1]); } catch (NumberFormatException ignored) { }
        if (id == null) { enviarMensaje(res, 400, false, "La ruta debe ser /envios/{id}/estado."); return; }
        JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
        String estado = body.has("estado") && !body.get("estado").isJsonNull() ? body.get("estado").getAsString() : null;
        if (estado == null || estado.isBlank()) { enviarMensaje(res, 400, false, "El estado es obligatorio."); return; }
        if (dao.cambiarEstado(id, estado)) enviarMensaje(res, 200, true, "Estado del envío actualizado.");
        else enviarMensaje(res, 409, false, "No se pudo actualizar el estado del pedido relacionado.");
    }

    private Envio desdeJson(JsonObject j) {
        Envio e = new Envio(); e.setPedidoId(intValue(j, "pedido_id")); e.setDireccionId(intValue(j, "direccion_id"));
        e.setEmpleadoId(nullableInt(j, "empleado_id")); e.setCostoEnvio(decimal(j, "costo_envio"));
        e.setFechaSalida(timestamp(j, "fecha_salida")); e.setFechaEntregaReal(timestamp(j, "fecha_entrega_real"));
        e.setNotas(text(j, "notas")); return e;
    }

    private boolean valido(Envio e) { return e.getPedidoId() > 0 && e.getDireccionId() > 0; }
    private String text(JsonObject j, String k) { return !j.has(k) || j.get(k).isJsonNull() ? null : j.get(k).getAsString(); }
    private int intValue(JsonObject j, String k) { try { return j.get(k).getAsInt(); } catch (Exception e) { return 0; } }
    private Integer nullableInt(JsonObject j, String k) { try { return j.has(k) && !j.get(k).isJsonNull() && !j.get(k).getAsString().isBlank() ? j.get(k).getAsInt() : null; } catch (Exception e) { return null; } }
    private java.math.BigDecimal decimal(JsonObject j, String k) { try { return j.has(k) && !j.get(k).isJsonNull() ? j.get(k).getAsBigDecimal() : null; } catch (Exception e) { return null; } }
    private Timestamp timestamp(JsonObject j, String k) {
        String s = text(j, k); if (s == null || s.isBlank()) return null;
        try { return Timestamp.valueOf(LocalDateTime.parse(s.length() == 10 ? s + "T00:00:00" : s)); }
        catch (Exception e) { try { return Timestamp.valueOf(LocalDate.parse(s).atStartOfDay()); } catch (Exception ignored) { return null; } }
    }

    private List<Map<String, Object>> listarOpcionesDirecciones() {
        List<Map<String, Object>> salida = new ArrayList<>();
        for (var d : direccionDao.listarTodasDireccionesCliente()) {
            Map<String, Object> m = new LinkedHashMap<>(); m.put("id", d.getDireccionId());
            m.put("descripcion", String.join(", ", java.util.stream.Stream.of(d.getAlias(), d.getCalle(), d.getNumero(), d.getColonia(), d.getCiudad())
                    .filter(v -> v != null && !v.isBlank()).toList())); salida.add(m);
        }
        return salida;
    }
}
