package ServletGeneral;

import Dao.OperacionesDAO;
import Dao.PagoDAO;
import Modelos.PagoVenta;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;

@WebServlet(urlPatterns = {"/api/pagos", "/api/pagos/*"})
public class PagosServlet extends BaseServlet {
    private final PagoDAO dao=new PagoDAO();
    private final OperacionesDAO operaciones=new OperacionesDAO();

    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException{
        String ruta=req.getPathInfo(); if(ruta==null||"/".equals(ruta))enviarJson(res,200,dao.listarPagos());
        else enviarMensaje(res,404,false,"Ruta de pagos no encontrada.");
    }
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws IOException{
        String ruta=req.getPathInfo(); if(ruta==null)ruta="/";
        JsonObject body=JsonParser.parseReader(req.getReader()).getAsJsonObject();
        if("/".equals(ruta)||ruta.isBlank()){
            PagoVenta p=new PagoVenta();p.setVentaId(numero(body,"venta_id"));p.setMetodoPagoId(numero(body,"metodo_pago_id"));
            try{p.setMonto(body.get("monto").getAsBigDecimal());}catch(Exception ignored){}
            p.setRegistradoPor(body.has("registrado_por")?numero(body,"registrado_por"):null);
            if(p.getVentaId()==null||p.getMetodoPagoId()==null||p.getMonto()==null||p.getMonto().signum()<=0){enviarMensaje(res,400,false,"venta_id, metodo_pago_id y monto positivo son obligatorios.");return;}
            boolean ok=operaciones.registrarPagoVenta(p);enviarMensaje(res,ok?201:409,ok,ok?"Pago registrado.":"No se pudo registrar el pago.");return;
        }
        // En Glasss no existen tablas/modelos de facturación electrónica, arqueo de caja ni generación de archivos.
        enviarMensaje(res,501,false,"Esta operación requiere un módulo de caja/facturación que no está definido en el backend.");
    }
    private Integer numero(JsonObject b,String k){try{return b.has(k)&&!b.get(k).isJsonNull()?b.get(k).getAsInt():null;}catch(Exception e){return null;}}
}
