package Dao;

import ConexionDB.CifradoAES;
import ConexionDB.Conexion;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Consultas de solo lectura para las vistas de monitoreo del frontend. */
public class MonitoreoDAO {
    public Map<String,Object> kpis(String periodo){
        Map<String,Object> m=new LinkedHashMap<>();m.put("pend",0);m.put("prep",0);m.put("ruta",0);m.put("inc",0);m.put("efi",0);m.put("entreg",0);m.put("cancel",0);m.put("retraso",0);m.put("prom","—");
        String sql="SELECT lower(ep.nombre_estado) estado,COUNT(*) cantidad FROM pedido p JOIN estado_pedido ep ON ep.estado_pedido_id=p.estado_pedido_id WHERE "+filtro("p.fecha_pedido",periodo)+" GROUP BY ep.nombre_estado";
        try(Connection c=Conexion.getConexion();PreparedStatement ps=c.prepareStatement(sql);ResultSet rs=ps.executeQuery()){
            while(rs.next()){String e=rs.getString(1);int n=rs.getInt(2);if(e.contains("pend"))m.put("pend",n);else if(e.contains("prep"))m.put("prep",n);else if(e.contains("ruta")||e.contains("camino"))m.put("ruta",n);else if(e.contains("incid"))m.put("inc",n);else if(e.contains("entreg"))m.put("entreg",n);else if(e.contains("cancel"))m.put("cancel",n);}
        }catch(SQLException e){e.printStackTrace();}return m;
    }
    public List<Map<String,Object>> ranking(String periodo){
        List<Map<String,Object>> r=new ArrayList<>();String sql="SELECT p.nombre,COALESCE(c.nombre_categoria,'') categoria,COALESCE(SUM(dv.cantidad),0) ventas,COALESCE(ip.stock_disponible,0) stock FROM detalle_venta dv JOIN venta v ON v.venta_id=dv.venta_id JOIN producto p ON p.producto_id=dv.producto_id LEFT JOIN categoria c ON c.categoria_id=p.categoria_id LEFT JOIN inventario_producto ip ON ip.producto_id=p.producto_id WHERE "+filtro("v.fecha_venta",periodo)+" GROUP BY p.nombre,c.nombre_categoria,ip.stock_disponible ORDER BY ventas DESC LIMIT 10";
        try(Connection c=Conexion.getConexion();PreparedStatement ps=c.prepareStatement(sql);ResultSet rs=ps.executeQuery()){while(rs.next()){Map<String,Object> m=new LinkedHashMap<>();m.put("nombre",rs.getString("nombre"));m.put("icono","");m.put("cat",rs.getString("categoria"));m.put("ventas",rs.getInt("ventas"));m.put("stock",rs.getInt("stock"));r.add(m);}}catch(SQLException e){e.printStackTrace();}return r;
    }
    public Map<String,Object> ventas(String periodo){
        Map<String,Object> result=new LinkedHashMap<>();List<String> etiquetas=new ArrayList<>();List<java.math.BigDecimal> valores=new ArrayList<>();java.math.BigDecimal total=java.math.BigDecimal.ZERO;
        String unidad="hoy".equals(periodo)?"hour":"day";String sql="SELECT date_trunc('"+unidad+"',fecha_venta) momento,SUM(total) total FROM venta WHERE "+filtro("fecha_venta",periodo)+" GROUP BY momento ORDER BY momento";
        try(Connection c=Conexion.getConexion();PreparedStatement ps=c.prepareStatement(sql);ResultSet rs=ps.executeQuery()){while(rs.next()){java.sql.Timestamp ts=rs.getTimestamp("momento");etiquetas.add("hoy".equals(periodo)?String.format("%02d:00",ts.toLocalDateTime().getHour()):ts.toLocalDateTime().toLocalDate().toString());java.math.BigDecimal v=rs.getBigDecimal("total");valores.add(v);total=total.add(v);}}catch(SQLException e){e.printStackTrace();}
        result.put("etiquetas",etiquetas);result.put("valores",valores);result.put("total",total);return result;
    }
    public List<Map<String,Object>> seguimiento(){
        List<Map<String,Object>> r=new ArrayList<>();String sql="SELECT e.envio_id,p.pedido_id,c.nombre cliente,p.fecha_entrega_programada,ep.nombre_estado,em.nombre conductor,em.ap_paterno conductor_ap FROM envio e JOIN pedido p ON p.pedido_id=e.pedido_id LEFT JOIN cliente c ON c.cliente_id=p.cliente_id LEFT JOIN estado_pedido ep ON ep.estado_pedido_id=p.estado_pedido_id LEFT JOIN empleado em ON em.empleado_id=e.empleado_id WHERE lower(ep.nombre_estado) NOT LIKE '%entreg%' AND lower(ep.nombre_estado) NOT LIKE '%cancel%' ORDER BY p.fecha_entrega_programada";
        try(Connection c=Conexion.getConexion();PreparedStatement ps=c.prepareStatement(sql);ResultSet rs=ps.executeQuery()){while(rs.next()){Map<String,Object> m=new LinkedHashMap<>();m.put("folio","#"+rs.getInt("pedido_id"));m.put("cliente",CifradoAES.descifrar(rs.getString("cliente")));java.sql.Timestamp ts=rs.getTimestamp("fecha_entrega_programada");m.put("hora",ts==null?"":ts.toLocalDateTime().toLocalTime().toString());m.put("estado",rs.getString("nombre_estado"));m.put("conductor",join(CifradoAES.descifrar(rs.getString("conductor")),CifradoAES.descifrar(rs.getString("conductor_ap"))));r.add(m);}}catch(SQLException e){e.printStackTrace();}return r;
    }
    public List<Object[]> materiaCritica(){List<Object[]> r=new ArrayList<>();String sql="SELECT p.nombre,ip.stock_disponible FROM inventario_producto ip JOIN producto p ON p.producto_id=ip.producto_id WHERE ip.stock_disponible<=ip.stock_minimo ORDER BY ip.stock_disponible";try(Connection c=Conexion.getConexion();PreparedStatement ps=c.prepareStatement(sql);ResultSet rs=ps.executeQuery()){while(rs.next())r.add(new Object[]{rs.getString(1),rs.getInt(2)});}catch(SQLException e){e.printStackTrace();}return r;}
    public List<Object[]> porCaducar(){List<Object[]> r=new ArrayList<>();String sql="SELECT i.nombre,l.fecha_caducidad,l.cantidad FROM lote_inventario l JOIN ingrediente i ON i.ingrediente_id=l.ingrediente_id WHERE l.fecha_caducidad<=CURRENT_DATE+INTERVAL '30 days' ORDER BY l.fecha_caducidad";try(Connection c=Conexion.getConexion();PreparedStatement ps=c.prepareStatement(sql);ResultSet rs=ps.executeQuery()){while(rs.next())r.add(new Object[]{rs.getString(1),rs.getDate(2)==null?"":rs.getDate(2).toString(),String.valueOf(rs.getBigDecimal(3))});}catch(SQLException e){e.printStackTrace();}return r;}
    public List<List<Integer>> demanda(){List<List<Integer>> grid=new ArrayList<>();for(int h=0;h<15;h++){List<Integer> row=new ArrayList<>();for(int d=0;d<7;d++)row.add(0);grid.add(row);}String sql="SELECT EXTRACT(HOUR FROM fecha_pedido)::int hora,EXTRACT(ISODOW FROM fecha_pedido)::int dia,COUNT(*) n FROM pedido WHERE fecha_pedido>=CURRENT_DATE-INTERVAL '30 days' GROUP BY hora,dia";try(Connection c=Conexion.getConexion();PreparedStatement ps=c.prepareStatement(sql);ResultSet rs=ps.executeQuery()){while(rs.next()){int h=rs.getInt(1)-8,d=rs.getInt(2)-1;if(h>=0&&h<15&&d>=0&&d<7)grid.get(h).set(d,Math.min(4,rs.getInt(3)));}}catch(SQLException e){e.printStackTrace();}return grid;}
    private String filtro(String columna,String periodo){return switch(periodo==null?"mes":periodo){case "hoy"->columna+">=CURRENT_DATE";case "semana"->columna+">=date_trunc('week',CURRENT_DATE)";default->columna+">=date_trunc('month',CURRENT_DATE)";};}
    private String join(String...v){return java.util.Arrays.stream(v).filter(x->x!=null&&!x.isBlank()).collect(java.util.stream.Collectors.joining(" "));}
}
