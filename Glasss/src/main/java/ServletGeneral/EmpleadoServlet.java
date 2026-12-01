package ServletGeneral;

import Dao.EmpleadoDAO;
import Dao.SeguridadDAO;
import Modelos.Empleado;
import Modelos.Permiso;
import Seguridad.JwtService;
import Seguridad.PasswordHasher;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/empleados", "/api/empleados/*"})
public class EmpleadoServlet extends BaseServlet {
    private final EmpleadoDAO dao = new EmpleadoDAO();

    @Override protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        List<Map<String, Object>> salida = new ArrayList<>();
        for (Empleado e : dao.listar()) {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("empleadoId", e.getEmpleadoId()); fila.put("id", e.getEmpleadoId());
            fila.put("nombre", e.getNombre()); fila.put("apPaterno", e.getApPaterno()); fila.put("apMaterno", e.getApMaterno());
            fila.put("descripcion", String.join(" ", java.util.stream.Stream.of(e.getNombre(), e.getApPaterno(), e.getApMaterno()).filter(v -> v != null && !v.isBlank()).toList()));
            fila.put("rolId", e.getRolId()); fila.put("bloqueado", e.getBloqueado()); salida.add(fila);
        }
        enviarJson(res, HttpServletResponse.SC_OK, salida);
    }

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String ruta = req.getPathInfo();
        if ("/login".equals(ruta)) { iniciarSesion(req, res); return; }
        Empleado nuevo = gson.fromJson(req.getReader(), Empleado.class);
        if (nuevo == null || nuevo.getNombreUsuario() == null || nuevo.getNombreUsuario().isBlank()
                || nuevo.getClaveHash() == null || nuevo.getClaveHash().isBlank() || nuevo.getRolId() == null) {
            enviarMensaje(res, HttpServletResponse.SC_BAD_REQUEST, false, "Usuario, contraseña y rol son obligatorios."); return;
        }
        if (EmpleadoDAO.insertar(nuevo)) enviarMensaje(res, HttpServletResponse.SC_CREATED, true, "Empleado registrado.");
        else enviarMensaje(res, HttpServletResponse.SC_CONFLICT, false, "No se pudo registrar el empleado.");
    }

    private void iniciarSesion(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Empleado credenciales = gson.fromJson(req.getReader(), Empleado.class);
        if (credenciales == null || credenciales.getNombreUsuario() == null || credenciales.getNombreUsuario().isBlank()
                || credenciales.getClaveHash() == null || credenciales.getClaveHash().isBlank()) {
            enviarMensaje(res, HttpServletResponse.SC_BAD_REQUEST, false, "Usuario y contraseña son obligatorios."); return;
        }
        Empleado empleado = dao.buscarPorUsuario(credenciales.getNombreUsuario());
        if (empleado == null) { enviarMensaje(res, HttpServletResponse.SC_UNAUTHORIZED, false, "Usuario o contraseña incorrectos."); return; }
        if (empleado.getBloqueado() != null && empleado.getBloqueado() == 1) {
            enviarMensaje(res, HttpServletResponse.SC_FORBIDDEN, false, "Usuario bloqueado."); return;
        }
        String claveAlmacenada = empleado.getClaveHash();
        if (!PasswordHasher.verificar(credenciales.getClaveHash(), claveAlmacenada)) {
            enviarMensaje(res, HttpServletResponse.SC_UNAUTHORIZED, false, "Usuario o contraseña incorrectos."); return;
        }
        // Migra al formato PBKDF2 en el primer login correcto, sin invalidar las contraseñas AES heredadas.
        if (!PasswordHasher.esHash(claveAlmacenada)) dao.actualizarClaveHash(empleado.getEmpleadoId(), PasswordHasher.hash(credenciales.getClaveHash()));
        if (empleado.getRolId() == null) { enviarMensaje(res, HttpServletResponse.SC_FORBIDDEN, false, "El empleado no tiene un rol asignado."); return; }

        String token = JwtService.crear(empleado);
        Map<String, Object> usuario = new LinkedHashMap<>();
        List<String> permisos = new SeguridadDAO().listarPermisosPorRol(empleado.getRolId())
                .stream()
                .map(Permiso::getNombrePermiso)
                .filter(nombre -> nombre != null && !nombre.isBlank())
                .toList();
        usuario.put("id", empleado.getEmpleadoId()); usuario.put("nombre", empleado.getNombreUsuario());
        usuario.put("id_rol", empleado.getRolId()); usuario.put("rolId", empleado.getRolId());
        usuario.put("permisos", permisos);
        Map<String, Object> respuesta = new LinkedHashMap<>(); respuesta.put("token", token); respuesta.put("usuario", usuario);
        enviarJson(res, HttpServletResponse.SC_OK, respuesta);
    }
}
