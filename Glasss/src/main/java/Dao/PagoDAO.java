package Dao;

import ConexionDB.CifradoAES;
import ConexionDB.Conexion;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PagoDAO {
    public List<Map<String,Object>> listarPagos() {
        List<Map<String,Object>> salida=new ArrayList<>();
        String sql="SELECT pv.pago_venta_id,pv.venta_id,pv.metodo_pago_id,pv.monto,pv.pagado_en,c.nombre AS cliente,mp.nombre_metodo "
                +"FROM pago_venta pv LEFT JOIN venta v ON v.venta_id=pv.venta_id LEFT JOIN cliente c ON c.cliente_id=v.cliente_id "
                +"LEFT JOIN metodo_pago mp ON mp.metodo_pago_id=pv.metodo_pago_id ORDER BY pv.pagado_en DESC";
        try(Connection con=Conexion.getConexion();PreparedStatement ps=con.prepareStatement(sql);ResultSet rs=ps.executeQuery()){
            while(rs.next()){Map<String,Object> m=new LinkedHashMap<>();m.put("pago_id",rs.getInt("pago_venta_id"));m.put("venta_id",rs.getObject("venta_id"));
                m.put("cliente",CifradoAES.descifrar(rs.getString("cliente")));m.put("fecha_hora",rs.getTimestamp("pagado_en"));
                m.put("metodo_pago_id",rs.getObject("metodo_pago_id"));m.put("metodo_pago",CifradoAES.descifrar(rs.getString("nombre_metodo")));m.put("monto",rs.getBigDecimal("monto"));salida.add(m);}
        }catch(SQLException e){e.printStackTrace();}return salida;
    }

    public List<Map<String,Object>> listarVentas() {
        List<Map<String,Object>> salida=new ArrayList<>();
        String sql="SELECT v.venta_id,v.pedido_id,v.total,c.nombre AS cliente,COALESCE(SUM(pv.monto),0) AS pagado FROM venta v "
                +"LEFT JOIN cliente c ON c.cliente_id=v.cliente_id LEFT JOIN pago_venta pv ON pv.venta_id=v.venta_id "
                +"GROUP BY v.venta_id,v.pedido_id,v.total,c.nombre ORDER BY v.fecha_venta DESC";
        try(Connection con=Conexion.getConexion();PreparedStatement ps=con.prepareStatement(sql);ResultSet rs=ps.executeQuery()){
            while(rs.next()){Map<String,Object> m=new LinkedHashMap<>();int id=rs.getInt("venta_id");m.put("venta_id",id);
                Object pedido=rs.getObject("pedido_id");m.put("pedido_referencia",pedido==null?"Venta #"+id:"Pedido #"+pedido);
                m.put("total",rs.getBigDecimal("total"));m.put("saldo",rs.getBigDecimal("total").subtract(rs.getBigDecimal("pagado")));
                m.put("cliente",CifradoAES.descifrar(rs.getString("cliente")));m.put("productos",productosVenta(con,id));salida.add(m);}
        }catch(SQLException e){e.printStackTrace();}return salida;
    }

    private List<Map<String,Object>> productosVenta(Connection con,int ventaId)throws SQLException{
        List<Map<String,Object>> lista=new ArrayList<>();
        try(PreparedStatement ps=con.prepareStatement("SELECT p.nombre,dv.cantidad FROM detalle_venta dv JOIN producto p ON p.producto_id=dv.producto_id WHERE dv.venta_id=?")){
            ps.setInt(1,ventaId);try(ResultSet rs=ps.executeQuery()){while(rs.next()){Map<String,Object> m=new LinkedHashMap<>();m.put("nombre",rs.getString("nombre"));m.put("cantidad",rs.getInt("cantidad"));lista.add(m);}}
        }return lista;
    }
}
