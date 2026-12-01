package ServletGeneral;

import Dao.OperacionesDAO;
import Dao.PedidoDAO;
import Modelos.Agenda;
import Modelos.Anticipo;
import Modelos.Compra;
import Modelos.DetalleCompra;
import Modelos.Envio;
import Modelos.PagoVenta;
import Modelos.Pedido;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.math.BigDecimal;
import java.sql.Date;

@WebServlet(urlPatterns = {"/api/operaciones/*", "/api/ventas/pedidos"})
public class OperacionesServlet extends BaseServlet {
    private final OperacionesDAO dao = new OperacionesDAO();
    private final PedidoDAO pedidos = new PedidoDAO();

    @Override protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = ruta(req);
        if ("/agenda".equals(ruta)) enviarJson(res, 200, dao.listarAgenda());
        else if ("/compras".equals(ruta)) enviarJson(res, 200, dao.listarCompras());
        else if (ruta != null && ruta.matches("/compras/\\d+")) {
            Map<String, Object> compra = dao.obtenerCompra(Integer.parseInt(ruta.substring("/compras/".length())));
            if (compra == null) enviarMensaje(res, 404, false, "Compra no encontrada."); else enviarJson(res, 200, compra);
        } else if ("/pedidos".equals(ruta)) enviarJson(res, 200, pedidos.listar());
        else if (ruta != null && ruta.matches("/pedidos/\\d+")) {
            Map<String, Object> pedido = pedidos.buscar(Integer.parseInt(ruta.substring("/pedidos/".length())));
            if (pedido == null) enviarMensaje(res, 404, false, "Pedido no encontrado."); else enviarJson(res, 200, pedido);
        } else enviarMensaje(res, 404, false, "Ruta no encontrada.");
    }

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = ruta(req);
        if (ruta.matches("/compras/\\d+/recibir")) { recibirCompra(ruta, req, res); return; }
        if (ruta.matches("/pedidos/\\d+/cancelar")) {
            int id = Integer.parseInt(ruta.split("/")[2]); JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
            Integer estadoId = pedidos.idEstado("Cancelado"); if (estadoId == null) estadoId = pedidos.idEstado("Cancelada");
            if (estadoId == null || !pedidos.cambiarEstado(id, estadoId)) { enviarMensaje(res, 404, false, "Pedido o estado Cancelado no encontrado."); return; }
            Map<String,Object> respuesta = new LinkedHashMap<>(pedidos.buscar(id));
            respuesta.put("motivoCancelacion", body.has("motivo") ? body.get("motivo").getAsString() : null);
            respuesta.put("comentarioCancelacion", body.has("comentario") ? body.get("comentario").getAsString() : null);
            enviarJson(res, 200, respuesta); return;
        }
        switch (ruta) {
            case "/compras" -> {
                Compra compra;
                try { compra = parseCompra(JsonParser.parseReader(req.getReader()).getAsJsonObject()); }
                catch (RuntimeException e) { enviarMensaje(res, 400, false, "Los datos de la compra no tienen el formato esperado."); return; }
                if (compra == null || compra.getProveedorId() == null || compra.getDetalles() == null || compra.getDetalles().isEmpty()
                        || compra.getDetalles().stream().anyMatch(d -> d.getIngredienteId() == null || d.getCantidad() == null || d.getCantidad().signum() <= 0 || d.getPrecioUnitario() == null || d.getPrecioUnitario().signum() < 0)) {
                    enviarMensaje(res, 400, false, "La compra requiere proveedor y detalles con cantidades y precios válidos."); return;
                }
                Integer id = dao.registrarCompra(compra);
                if (id == null) enviarMensaje(res, 500, false, "Error al registrar compra."); else enviarJson(res, 201, dao.obtenerCompra(id));
            }
            case "/pedidos" -> {
                Integer id = pedidos.crear(JsonParser.parseReader(req.getReader()).getAsJsonObject());
                if (id == null) enviarMensaje(res, 400, false, "No se pudo crear el pedido. Revisa cliente, prioridad y productos.");
                else enviarJson(res, 201, pedidos.buscar(id));
            }
            case "/envios" -> {
                boolean ok = dao.insertarEnvio(gson.fromJson(req.getReader(), Envio.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Envío registrado." : "Error al registrar envío.");
            }
            case "/pagos" -> {
                boolean ok = dao.registrarPagoVenta(gson.fromJson(req.getReader(), PagoVenta.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Pago registrado." : "Error al registrar pago.");
            }
            case "/anticipos" -> {
                boolean ok = dao.registrarAnticipo(gson.fromJson(req.getReader(), Anticipo.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Anticipo registrado." : "Error al registrar anticipo.");
            }
            case "/agenda" -> {
                boolean ok = dao.agendarEvento(gson.fromJson(req.getReader(), Agenda.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Evento agendado." : "Error al agendar evento.");
            }
            default -> enviarMensaje(res, 404, false, "Ruta no válida.");
        }
    }

    @Override protected void doPatch(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = ruta(req);
        if (ruta != null && ruta.matches("/pedidos/\\d+/(estado|prioridad)")) {
            String[] p = ruta.split("/"); int id = Integer.parseInt(p[2]); JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
            int valor = body.has("estadoPedidoId") ? body.get("estadoPedidoId").getAsInt() : body.has("prioridadId") ? body.get("prioridadId").getAsInt() : 0;
            boolean ok = valor > 0 && ("estado".equals(p[3])
                    ? pedidos.existeCatalogo("estado_pedido", "estado_pedido_id", valor) && pedidos.cambiarEstado(id, valor)
                    : pedidos.existeCatalogo("prioridad", "prioridad_id", valor) && pedidos.cambiarPrioridad(id, valor));
            if (ok) enviarJson(res, 200, pedidos.buscar(id)); else enviarMensaje(res, 404, false, "Pedido, estado o prioridad no encontrado.");
            return;
        }
        if (ruta == null || !ruta.matches("/compras/\\d+")) { enviarMensaje(res, 404, false, "Ruta no encontrada."); return; }
        int id = Integer.parseInt(ruta.substring("/compras/".length()));
        JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
        String estado = body.has("estado") ? body.get("estado").getAsString() : null;
        if (estado == null || !estado.equalsIgnoreCase("Cancelada")) { enviarMensaje(res, 400, false, "Solo se admite cambiar la compra al estado Cancelada."); return; }
        if (dao.cambiarEstadoCompra(id, estado)) enviarJson(res, 200, dao.obtenerCompra(id));
        else enviarMensaje(res, 404, false, "Compra o estado no encontrado.");
    }

    @Override protected void doPut(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = ruta(req);
        if (ruta != null && ruta.matches("/pedidos/\\d+")) {
            int id = Integer.parseInt(ruta.substring("/pedidos/".length())); JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
            if (pedidos.actualizarBasico(id, body)) enviarJson(res, 200, pedidos.buscar(id));
            else enviarMensaje(res, 404, false, "Pedido no encontrado o datos inválidos.");
            return;
        }
        enviarMensaje(res, 404, false, "Ruta no encontrada.");
    }

    private String ruta(HttpServletRequest req) {
        String path = req.getPathInfo();
        if (path == null || path.isBlank()) return req.getServletPath().endsWith("/ventas/pedidos") ? "/pedidos" : "";
        return path;
    }

    private void recibirCompra(String ruta, HttpServletRequest req, HttpServletResponse res) throws IOException {
        int id = Integer.parseInt(ruta.split("/")[2]);
        JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
        if (!body.has("lotes") || !body.get("lotes").isJsonArray()) { enviarMensaje(res, 400, false, "Debes enviar la lista lotes."); return; }
        Type tipo = new TypeToken<List<Map<String, Object>>>() {}.getType();
        List<Map<String, Object>> lotes = gson.fromJson(body.get("lotes"), tipo);
        if (dao.recibirCompra(id, lotes)) enviarJson(res, 200, dao.obtenerCompra(id));
        else enviarMensaje(res, 409, false, "No se pudo recibir la compra; revisa los lotes y el estado.");
    }

    private Compra parseCompra(JsonObject body) {
        Compra c = new Compra();
        if (body.has("proveedorId") && !body.get("proveedorId").isJsonNull()) c.setProveedorId(body.get("proveedorId").getAsInt());
        if (body.has("estadoCompraId") && !body.get("estadoCompraId").isJsonNull()) c.setEstadoCompraId(body.get("estadoCompraId").getAsInt());
        if (body.has("fechaEsperada") && !body.get("fechaEsperada").isJsonNull() && !body.get("fechaEsperada").getAsString().isBlank())
            c.setFechaEsperada(Date.valueOf(body.get("fechaEsperada").getAsString().substring(0, 10)));
        if (body.has("detalles") && body.get("detalles").isJsonArray()) {
            Type t = new TypeToken<List<DetalleCompra>>() {}.getType(); c.setDetalles(gson.fromJson(body.get("detalles"), t));
            if (c.getDetalles() != null) for (DetalleCompra d : c.getDetalles()) if (d.getCantidad() != null && d.getPrecioUnitario() != null) d.setSubtotal(d.getCantidad().multiply(d.getPrecioUnitario()));
        }
        return c;
    }
}
