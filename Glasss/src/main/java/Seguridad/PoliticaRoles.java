package Seguridad;

import java.util.List;
import java.util.Map;

/** Permisos de la API definidos en el backend para cada rol del sistema. */
public final class PoliticaRoles {
    private static final List<String> ADMINISTRADOR = List.of(
            "CLIENTES_CONSULTAR", "CLIENTES_GESTIONAR", "EMPLEADOS_CONSULTAR", "EMPLEADOS_GESTIONAR",
            "PRODUCTOS_CONSULTAR", "PRODUCTOS_GESTIONAR", "INGREDIENTES_CONSULTAR",
            "INGREDIENTES_GESTIONAR", "INVENTARIO_CONSULTAR", "INVENTARIO_GESTIONAR",
            "COMPRAS_CONSULTAR", "COMPRAS_GESTIONAR", "PEDIDOS_CONSULTAR",
            "PEDIDOS_GESTIONAR", "VENTAS_CONSULTAR", "VENTAS_GESTIONAR",
            "PAGOS_GESTIONAR", "ENVIOS_CONSULTAR", "ENVIOS_GESTIONAR",
            "AGENDA_CONSULTAR", "AGENDA_GESTIONAR", "ROLES_GESTIONAR",
            "AUDITORIAS_CONSULTAR", "RECETAS_CONSULTAR", "RECETAS_GESTIONAR"
    );

    // Contrato alineado a ROLES_SISTEMA del frontend. Se añaden permisos de consulta
    // necesarios para cargar datos relacionados dentro de los módulos permitidos.
    private static final Map<Integer, List<String>> POR_ROL = Map.of(
            1, ADMINISTRADOR,
            2, List.of(
                    "PEDIDOS_CONSULTAR", "PEDIDOS_GESTIONAR",
                    "PRODUCTOS_CONSULTAR", "PRODUCTOS_GESTIONAR",
                    "INGREDIENTES_CONSULTAR", "INGREDIENTES_GESTIONAR",
                    "INVENTARIO_CONSULTAR", "INVENTARIO_GESTIONAR",
                    "RECETAS_CONSULTAR", "RECETAS_GESTIONAR",
                    "CLIENTES_CONSULTAR"
            ),
            3, List.of(
                    "PEDIDOS_CONSULTAR", "PEDIDOS_GESTIONAR", "PAGOS_GESTIONAR",
                    "VENTAS_CONSULTAR", "VENTAS_GESTIONAR", "CLIENTES_CONSULTAR",
                    "CLIENTES_GESTIONAR", "PRODUCTOS_CONSULTAR"
            ),
            4, List.of(
                    "ENVIOS_CONSULTAR", "ENVIOS_GESTIONAR", "PEDIDOS_CONSULTAR",
                    "PEDIDOS_GESTIONAR",
                    "CLIENTES_CONSULTAR", "PRODUCTOS_CONSULTAR", "EMPLEADOS_CONSULTAR"
            )
    );

    private PoliticaRoles() { }

    public static List<String> permisosDe(int rolId) {
        return POR_ROL.getOrDefault(rolId, List.of());
    }

    public static boolean tienePermiso(int rolId, String permiso) {
        return permiso != null && permisosDe(rolId).contains(permiso);
    }
}
