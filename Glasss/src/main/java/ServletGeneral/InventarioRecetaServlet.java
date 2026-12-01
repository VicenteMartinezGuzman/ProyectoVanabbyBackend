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
                Ingrediente nuevo = gson.fromJson(req.getReader(), Ingrediente.class);
                if (nuevo == null || nuevo.getNombre() == null || nuevo.getNombre().isBlank() || nuevo.getUnidadMedidaId() <= 0) {
                    enviarMensaje(res, 400, false, "Nombre y unidad de medida son obligatorios."); return;
                }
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
            Ingrediente editado = gson.fromJson(req.getReader(), Ingrediente.class);
            if (id == null || editado == null || editado.getNombre() == null || editado.getNombre().isBlank() || editado.getUnidadMedidaId() <= 0) {
                enviarMensaje(res, 400, false, "ID, nombre y unidad de medida son obligatorios."); return;
            }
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
}
