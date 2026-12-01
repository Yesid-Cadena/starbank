package com.starbank.controlador.gateway;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import java.math.BigDecimal;
import java.util.List;

public class GatewayCuentaLocal implements GatewayCuenta {
    private final ConfiguracionServicios config;
    public GatewayCuentaLocal(ConfiguracionServicios config) { this.config = config; }
    @Override public List<Cuenta> consultarPorCliente(Sesion sesion) { return config.obtenerCuentas().consultarPorCliente(sesion); }
    @Override public Cuenta abrirCuentaPropia(Sesion sesion, TipoCuenta tipo) { return config.obtenerCuentas().abrirCuentaPropia(sesion, tipo); }
    @Override public BigDecimal consultarSaldo(Sesion sesion, String numeroCuenta) { return config.obtenerCuentas().consultarSaldo(sesion, numeroCuenta); }
}
