package Seguridad;

import com.google.gson.Gson;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.logging.Logger;

/** Protege /api/** con Authorization: Bearer, dejando público únicamente el login y OPTIONS. */
public class JwtAuthFilter implements Filter {
    private static final Gson GSON = new Gson();
    private static final Logger LOGGER = Logger.getLogger(JwtAuthFilter.class.getName());

    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String path = req.getServletPath() + (req.getPathInfo() == null ? "" : req.getPathInfo());
        if ("OPTIONS".equalsIgnoreCase(req.getMethod()) || ("/api/empleados/login".equals(path) && "POST".equalsIgnoreCase(req.getMethod()))) {
            chain.doFilter(request, response); return;
        }
        String authorization = req.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length() <= 7) {
            noAutorizado(res); return;
        }
        final JwtService.Claims claims;
        try {
            claims = JwtService.validar(authorization.substring(7).trim());
        } catch (IllegalArgumentException e) {
            noAutorizado(res); return;
        }
        String permiso = PermisoEndpoint.requerido(path, req.getMethod());
        if (permiso == null) {
            LOGGER.warning(() -> "403 ruta sin regla de permiso: metodo=" + req.getMethod() + ", ruta=" + path);
            sinPermiso(res); return;
        }
        if (!PoliticaRoles.tienePermiso(claims.rolId, permiso)) {
            LOGGER.warning(() -> "403 rol sin permiso: rolId=" + claims.rolId + ", permiso=" + permiso
                    + ", metodo=" + req.getMethod() + ", ruta=" + path);
            sinPermiso(res); return;
        }
        req.setAttribute("empleadoId", claims.empleadoId);
        req.setAttribute("rolId", claims.rolId);
        req.setAttribute("permisoRequerido", permiso);
        chain.doFilter(request, response);
    }

    private void noAutorizado(HttpServletResponse res) throws IOException {
        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED); res.setContentType("application/json"); res.setCharacterEncoding("UTF-8");
        res.getWriter().write(GSON.toJson(Map.of("ok", false, "mensaje", "Token ausente, inválido o expirado.")));
    }

    private void sinPermiso(HttpServletResponse res) throws IOException {
        res.setStatus(HttpServletResponse.SC_FORBIDDEN); res.setContentType("application/json"); res.setCharacterEncoding("UTF-8");
        res.getWriter().write(GSON.toJson(Map.of("ok", false, "mensaje", "Tu rol no tiene permiso para realizar esta operación.")));
    }
}
