/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package ServletGeneral;

import Dao.InventarioYRecetaDAO;
import Modelos.Ingrediente;
import Modelos.InventarioProducto;
import Modelos.LoteInventario;
import Modelos.Receta;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 *
 * @author vicen
 */
@WebServlet(urlPatterns = {"/api/produccion/*"})
public class InventarioRecetaServlet extends BaseServlet {

    private final InventarioYRecetaDAO dao = new InventarioYRecetaDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo();
        if ("/ingredientes".equals(ruta)) {
            enviarJson(res, 200, dao.listarIngredientes());
        } else if (ruta != null && ruta.startsWith("/ingredientes/")) {
            try {
                int id = Integer.parseInt(ruta.substring("/ingredientes/".length()));
                enviarJson(res, 200, dao.buscarIngrediente(id));
            } catch (NumberFormatException e) {
                enviarMensaje(res, 400, false, "ID de ingrediente inválido.");
            }
        } else if ("/stock-producto".equals(ruta)) {
            enviarJson(res, 200, dao.listarStockProductos());
        } else {
            enviarMensaje(res, 404, false, "Ruta no encontrada.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo();
        boolean ok;
        switch (ruta != null ? ruta : "") {
            case "/ingredientes" -> {
                Ingrediente nuevo = leerIngrediente(req);
                if (nuevo == null || nuevo.getNombre() == null || nuevo.getNombre().isBlank() || nuevo.getUnidadMedidaId() <= 0) {
                    enviarMensaje(res, 400, false, "Nombre y unidad de medida son obligatorios."); return;
                }
                if (!valoresIngredienteValidos(nuevo)) { enviarMensaje(res, 400, false, "Costo, existencia y stock mínimo no pueden ser negativos."); return; }
                Ingrediente guardado = dao.insertarIngrediente(nuevo);
                if (guardado != null) enviarJson(res, 201, guardado);
                else enviarMensaje(res, 500, false, "Error al registrar ingrediente.");
            }
            case "/lotes" -> {
                ok = dao.registrarLote(gson.fromJson(req.getReader(), LoteInventario.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Lote registrado." : "Error al registrar lote.");
            }
            case "/recetas" -> {
                ok = dao.guardarRecetaCompleta(gson.fromJson(req.getReader(), Receta.class));
                enviarMensaje(res, ok ? 201 : 500, ok, ok ? "Receta guardada." : "Error al guardar receta.");
            }
            default -> enviarMensaje(res, 404, false, "Ruta no válida.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo();
        if ("/stock-producto".equals(ruta)) {
            boolean ok = dao.actualizarStockProducto(gson.fromJson(req.getReader(), InventarioProducto.class));
            enviarMensaje(res, ok ? 200 : 500, ok, ok ? "Stock actualizado." : "Error al actualizar stock.");
        } else if (ruta != null && ruta.startsWith("/ingredientes/")) {
            Integer id = idIngrediente(ruta);
            Ingrediente editado = leerIngrediente(req);
            if (id == null || editado == null || editado.getNombre() == null || editado.getNombre().isBlank() || editado.getUnidadMedidaId() <= 0) {
                enviarMensaje(res, 400, false, "ID, nombre y unidad de medida son obligatorios."); return;
            }
            if (!valoresIngredienteValidos(editado)) { enviarMensaje(res, 400, false, "Costo, existencia y stock mínimo no pueden ser negativos."); return; }
            editado.setIngredienteId(id);
            if (dao.actualizarIngrediente(id, editado)) enviarJson(res, 200, editado);
            else enviarMensaje(res, 404, false, "Ingrediente no encontrado.");
        } else {
            enviarMensaje(res, 404, false, "Ruta no válida.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Integer id = idIngrediente(req.getPathInfo());
        if (id == null) { enviarMensaje(res, 400, false, "Indica el ID del ingrediente en la URL."); return; }
        if (dao.eliminarIngrediente(id)) enviarMensaje(res, 200, true, "Ingrediente eliminado.");
        else enviarMensaje(res, 409, false, "No se pudo eliminar el ingrediente; puede tener lotes o recetas asociadas.");
    }

    private Integer idIngrediente(String ruta) {
        if (ruta == null || !ruta.startsWith("/ingredientes/")) return null;
        try { return Integer.parseInt(ruta.substring("/ingredientes/".length())); }
        catch (NumberFormatException e) { return null; }
    }

    private Ingrediente leerIngrediente(HttpServletRequest req) throws IOException {
        try {
            JsonObject body = JsonParser.parseReader(req.getReader()).getAsJsonObject();
            Ingrediente i = new Ingrediente();
            i.setNombre(texto(body, "nombre"));
            i.setUnidadMedidaId(entero(body, "unidadMedidaId", "unidad_medida_id"));
            i.setCostoPorUnidad(decimal(body, "costoPorUnidad", "costo_por_unidad", "costo"));
            i.setExistencia(decimal(body, "existencia", "cantidad"));
            i.setStockMinimo(decimal(body, "stockMinimo", "stock_minimo", "minimo"));
            i.setCategoria(texto(body, "categoria"));
            String caducidad = texto(body, "proximaCaducidad", "proxima_caducidad", "caducidad");
            if (caducidad != null && !caducidad.isBlank()) i.setProximaCaducidad(java.sql.Date.valueOf(caducidad.substring(0, 10)));
            return i;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String texto(JsonObject body, String... keys) {
        for (String key : keys) if (body.has(key) && !body.get(key).isJsonNull()) return body.get(key).getAsString();
        return null;
    }

    private int entero(JsonObject body, String... keys) {
        try { String valor = texto(body, keys); return valor == null || valor.isBlank() ? 0 : Integer.parseInt(valor); }
        catch (RuntimeException e) { return 0; }
    }

    private java.math.BigDecimal decimal(JsonObject body, String... keys) {
        try { String valor = texto(body, keys); return valor == null || valor.isBlank() ? java.math.BigDecimal.ZERO : new java.math.BigDecimal(valor); }
        catch (RuntimeException e) { return null; }
    }

    private boolean valoresIngredienteValidos(Ingrediente i) {
        return noNegativo(i.getCostoPorUnidad()) && noNegativo(i.getExistencia()) && noNegativo(i.getStockMinimo());
    }

    private boolean noNegativo(java.math.BigDecimal valor) { return valor == null || valor.signum() >= 0; }
}
