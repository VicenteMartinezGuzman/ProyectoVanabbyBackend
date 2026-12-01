package ServletGeneral;

import Dao.ProductoDAO;
import Modelos.Producto;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/productos", "/api/productos/*"})
public class ProductoServlet extends BaseServlet {
    private final ProductoDAO dao = new ProductoDAO();

    @Override protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        enviarJson(res, 200, dao.listar());
    }

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Producto p = gson.fromJson(req.getReader(), Producto.class);
        if (p == null || p.getNombre() == null || p.getNombre().isBlank() || p.getPrecio() == null) {
            enviarMensaje(res, 400, false, "Nombre y precio son obligatorios."); return;
        }
        Producto guardado = dao.insertar(p);
        if (guardado != null) enviarJson(res, 201, Map.of("ok", true, "mensaje", "Producto registrado.", "id", guardado.getProductoId()));
        else enviarMensaje(res, 500, false, "No se pudo registrar el producto.");
    }

    @Override protected void doPut(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Integer id = obtenerIdDeRuta(req); Producto p = gson.fromJson(req.getReader(), Producto.class);
        if (id == null || p == null || p.getNombre() == null || p.getNombre().isBlank() || p.getPrecio() == null) {
            enviarMensaje(res, 400, false, "ID, nombre y precio son obligatorios."); return;
        }
        if (dao.actualizar(id, p)) enviarJson(res, 200, Map.of("ok", true, "mensaje", "Producto actualizado.", "id", id));
        else enviarMensaje(res, 404, false, "Producto no encontrado.");
    }

    @Override protected void doDelete(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Integer id = obtenerIdDeRuta(req);
        if (id == null) { enviarMensaje(res, 400, false, "Indica el ID del producto en la URL."); return; }
        if (dao.eliminar(id)) enviarMensaje(res, 200, true, "Producto eliminado.");
        else enviarMensaje(res, 404, false, "Producto no encontrado o ligado a otros registros.");
    }
}
