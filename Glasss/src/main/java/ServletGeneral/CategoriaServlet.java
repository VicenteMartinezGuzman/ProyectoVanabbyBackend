/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package ServletGeneral;

/**
 *
 * @author vicen
 */
import Dao.CategoriaDAO;
import Modelos.Categoria;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 *
 * @author vicen
 */
@WebServlet(urlPatterns = {"/api/categorias", "/api/categorias/*"})
public class CategoriaServlet extends BaseServlet {

    private final CategoriaDAO dao = new CategoriaDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        enviarJson(res, HttpServletResponse.SC_OK, dao.listar());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Categoria nueva = gson.fromJson(req.getReader(), Categoria.class);
        if (nueva == null || nueva.getNombreCategoria() == null || nueva.getNombreCategoria().isBlank()) {
            enviarMensaje(res, HttpServletResponse.SC_BAD_REQUEST, false, "El nombre de la categoría es obligatorio.");
            return;
        }
        if (dao.insertar(nueva)) {
            enviarMensaje(res, HttpServletResponse.SC_CREATED, true, "Categoría registrada correctamente.");
        } else {
            enviarMensaje(res, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, false, "Error al guardar la categoría.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Integer id = obtenerIdDeRuta(req);
        Categoria editada = gson.fromJson(req.getReader(), Categoria.class);
        if (editada == null || editada.getNombreCategoria() == null || editada.getNombreCategoria().isBlank()) {
            enviarMensaje(res, HttpServletResponse.SC_BAD_REQUEST, false, "El nombre de la categoría es obligatorio.");
            return;
        }
        if (id != null) {
            editada.setCategoriaId(id);
        }
        if (dao.actualizar(editada)) {
            enviarMensaje(res, HttpServletResponse.SC_OK, true, "Categoría actualizada.");
        } else {
            enviarMensaje(res, HttpServletResponse.SC_NOT_FOUND, false, "No se pudo actualizar la categoría.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Integer id = obtenerIdDeRuta(req);
        if (id == null) {
            enviarMensaje(res, HttpServletResponse.SC_BAD_REQUEST, false, "Indica el ID en la URL (ej. /api/categorias/5).");
            return;
        }
        if (dao.eliminar(id)) {
            enviarMensaje(res, HttpServletResponse.SC_OK, true, "Categoría eliminada.");
        } else {
            enviarMensaje(res, HttpServletResponse.SC_NOT_FOUND, false, "Categoría no encontrada.");
        }
    }
}
