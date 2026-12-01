package com.starbank.controlador.gateway;

import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.modelo.enumeraciones.TipoTransaccion;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface GatewayTransaccion {
    Transaccion depositar(Sesion sesion, String numero, BigDecimal monto, String descripcion);
    Transaccion retirar(Sesion sesion, String numero, BigDecimal monto, String descripcion);
    Transaccion transferir(Sesion sesion, String origen, String destino, BigDecimal monto, String descripcion);
    List<Transaccion> historialCuenta(Sesion sesion, String numero, TipoTransaccion tipo, LocalDateTime desde, LocalDateTime hasta);
    List<Transaccion> historialCliente(Sesion sesion, TipoTransaccion tipo, LocalDateTime desde, LocalDateTime hasta);
}
