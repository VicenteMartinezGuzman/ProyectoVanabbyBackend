package ServletGeneral;

import Dao.MonitoreoDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/monitoreo/*", "/api/auditoria"})
public class MonitoreoServlet extends BaseServlet {
    private final MonitoreoDAO dao=new MonitoreoDAO();
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException{
        String ruta=req.getPathInfo();
        if("/api/auditoria".equals(req.getServletPath())){enviarJson(res,200,List.of());return;}
        if(ruta==null){enviarMensaje(res,404,false,"Ruta de monitoreo no encontrada.");return;}
        String periodo=req.getParameter("periodo");
        switch(ruta){
            case "/pedidos/kpis" -> enviarJson(res,200,dao.kpis(periodo));
            case "/productos/ranking" -> enviarJson(res,200,dao.ranking(periodo));
            case "/ventas" -> enviarJson(res,200,dao.ventas(periodo));
            case "/pedidos/seguimiento" -> enviarJson(res,200,dao.seguimiento());
            case "/almacen/materia-critica" -> enviarJson(res,200,dao.materiaCritica());
            case "/almacen/por-caducar" -> enviarJson(res,200,dao.porCaducar());
            // Glasss no incluye tablas/modelos de reseñas, bitácora, pasos de producción por pedido ni recepción de proveedor.
            // Se responden como listas vacías para mantener el contrato de lectura hasta incorporar esos módulos.
            case "/clientes/resenas", "/demanda" -> enviarJson(res,200,ruta.equals("/demanda")?dao.demanda():List.of());
            case "/clientes/historial", "/proveedores/tiempos", "/pedidos/pasos" -> enviarJson(res,200,List.of());
            default -> enviarMensaje(res,404,false,"Ruta de monitoreo no encontrada.");
        }
    }
}
