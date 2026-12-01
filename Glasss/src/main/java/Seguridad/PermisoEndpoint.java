package Seguridad;

import java.util.Locale;

/** Mapea las operaciones HTTP de la API al permiso requerido por la política del backend. */
final class PermisoEndpoint {
    private PermisoEndpoint() { }

    static String requerido(String path, String method) {
        if (path == null || method == null) return null;
        String p = path.replaceAll("/+$", "");
        String m = method.toUpperCase(Locale.ROOT);
        boolean lectura = "GET".equals(m);

        if (p.equals("/api/clientes") || p.startsWith("/api/clientes/")) return lectura ? "CLIENTES_CONSULTAR" : "CLIENTES_GESTIONAR";
        if (p.equals("/api/empleados") || p.startsWith("/api/empleados/"))
            return lectura ? "EMPLEADOS_CONSULTAR" : "EMPLEADOS_GESTIONAR";
        if (p.equals("/api/productos") || p.startsWith("/api/productos/")) return lectura ? "PRODUCTOS_CONSULTAR" : "PRODUCTOS_GESTIONAR";
        if (p.equals("/api/categorias") || p.startsWith("/api/categorias/")) return lectura ? "PRODUCTOS_CONSULTAR" : "PRODUCTOS_GESTIONAR";
        if (p.startsWith("/api/catalogos/")) return catalogo(p);

        if (p.startsWith("/api/produccion/")) {
            String subruta = p.substring("/api/produccion/".length());
            if (subruta.equals("ingredientes") || subruta.startsWith("ingredientes/"))
                return lectura ? "INGREDIENTES_CONSULTAR" : "INGREDIENTES_GESTIONAR";
            if (subruta.equals("recetas") || subruta.startsWith("recetas/"))
                return lectura ? "RECETAS_CONSULTAR" : "RECETAS_GESTIONAR";
            if (subruta.equals("lotes") || subruta.startsWith("lotes/") || subruta.equals("stock-producto"))
                return lectura ? "INVENTARIO_CONSULTAR" : "INVENTARIO_GESTIONAR";
            return null;
        }

        if (p.startsWith("/api/operaciones/") || p.equals("/api/ventas/pedidos")) {
            String subruta = p.equals("/api/ventas/pedidos") ? "pedidos" : p.substring("/api/operaciones/".length());
            return operacion(subruta, lectura);
        }
        if (p.equals("/api/ventas") || p.startsWith("/api/ventas/"))
            return lectura ? "VENTAS_CONSULTAR" : "VENTAS_GESTIONAR";
        if (p.equals("/api/pagos") || p.startsWith("/api/pagos/")) return "PAGOS_GESTIONAR";
        if (p.equals("/api/envios") || p.startsWith("/api/envios/") || p.equals("/api/direcciones"))
            return lectura ? "ENVIOS_CONSULTAR" : "ENVIOS_GESTIONAR";
        if (p.startsWith("/api/directorio/")) return lectura ? "COMPRAS_CONSULTAR" : "COMPRAS_GESTIONAR";
        if (p.equals("/api/monitoreo") || p.startsWith("/api/monitoreo/") || p.equals("/api/auditoria"))
            return "AUDITORIAS_CONSULTAR";
        if (p.startsWith("/api/seguridad/")) return "ROLES_GESTIONAR";

        // Ninguna ruta sin clasificar queda accesible solo por tener un JWT válido.
        return null;
    }

    private static String catalogo(String path) {
        if (path.endsWith("/categorias")) return "PRODUCTOS_CONSULTAR";
        if (path.endsWith("/metodos-pago") || path.endsWith("/estados-venta")) return "VENTAS_CONSULTAR";
        if (path.endsWith("/estados-pedido") || path.endsWith("/prioridades")) return "PEDIDOS_CONSULTAR";
        if (path.endsWith("/estados-compra")) return "COMPRAS_CONSULTAR";
        if (path.endsWith("/estados-agenda")) return "AGENDA_CONSULTAR";
        if (path.endsWith("/estados-anticipo")) return "PAGOS_GESTIONAR";
        if (path.endsWith("/unidades-medida")) return "INGREDIENTES_CONSULTAR";
        return null;
    }

    private static String operacion(String ruta, boolean lectura) {
        if (ruta.equals("agenda") || ruta.startsWith("agenda/")) return lectura ? "AGENDA_CONSULTAR" : "AGENDA_GESTIONAR";
        if (ruta.equals("compras") || ruta.startsWith("compras/")) return lectura ? "COMPRAS_CONSULTAR" : "COMPRAS_GESTIONAR";
        if (ruta.equals("pedidos") || ruta.startsWith("pedidos/")) return lectura ? "PEDIDOS_CONSULTAR" : "PEDIDOS_GESTIONAR";
        if (ruta.equals("envios") || ruta.startsWith("envios/")) return lectura ? "ENVIOS_CONSULTAR" : "ENVIOS_GESTIONAR";
        if (ruta.equals("pagos") || ruta.startsWith("pagos/") || ruta.equals("anticipos") || ruta.startsWith("anticipos/")) return "PAGOS_GESTIONAR";
        return null;
    }
}
