/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Modelos;

import java.math.BigDecimal;
import java.sql.Date;

/**
 *
 * @author vicen
 */
public class Ingrediente {

    private int ingredienteId;
    private String nombre;
    private int unidadMedidaId; // FK -> unidad_medida
    private BigDecimal costoPorUnidad;
    private BigDecimal existencia;
    private BigDecimal stockMinimo;
    private String categoria;
    private Date proximaCaducidad;

    public Ingrediente() {
    }

    public int getIngredienteId() {
        return ingredienteId;
    }

    public void setIngredienteId(int ingredienteId) {
        this.ingredienteId = ingredienteId;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public int getUnidadMedidaId() {
        return unidadMedidaId;
    }

    public void setUnidadMedidaId(int unidadMedidaId) {
        this.unidadMedidaId = unidadMedidaId;
    }

    public BigDecimal getCostoPorUnidad() {
        return costoPorUnidad;
    }

    public void setCostoPorUnidad(BigDecimal costoPorUnidad) {
        this.costoPorUnidad = costoPorUnidad;
    }

    public BigDecimal getExistencia() { return existencia; }
    public void setExistencia(BigDecimal existencia) { this.existencia = existencia; }
    public BigDecimal getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(BigDecimal stockMinimo) { this.stockMinimo = stockMinimo; }
    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }
    public Date getProximaCaducidad() { return proximaCaducidad; }
    public void setProximaCaducidad(Date proximaCaducidad) { this.proximaCaducidad = proximaCaducidad; }
}
