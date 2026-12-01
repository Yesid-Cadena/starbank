package com.starbank.controlador.gateway;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.modelo.enumeraciones.TipoTransaccion;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class GatewayTransaccionLocal implements GatewayTransaccion {
    private final ConfiguracionServicios config;
    public GatewayTransaccionLocal(ConfiguracionServicios config) { this.config = config; }
    @Override public Transaccion depositar(Sesion sesion, String numero, BigDecimal monto, String descripcion) { return config.obtenerTransacciones().depositar(sesion, numero, monto, descripcion); }
    @Override public Transaccion retirar(Sesion sesion, String numero, BigDecimal monto, String descripcion) { return config.obtenerTransacciones().retirar(sesion, numero, monto, descripcion); }
    @Override public Transaccion transferir(Sesion sesion, String origen, String destino, BigDecimal monto, String descripcion) { return config.obtenerTransacciones().transferir(sesion, origen, destino, monto, descripcion); }
    @Override public List<Transaccion> historialCuenta(Sesion sesion, String numero, TipoTransaccion tipo, LocalDateTime desde, LocalDateTime hasta) { return config.obtenerTransacciones().historialCuenta(sesion, numero, tipo, desde, hasta); }
    @Override public List<Transaccion> historialCliente(Sesion sesion, TipoTransaccion tipo, LocalDateTime desde, LocalDateTime hasta) { return config.obtenerTransacciones().historialCliente(sesion, tipo, desde, hasta); }
}
