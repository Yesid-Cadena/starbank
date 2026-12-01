package com.starbank.controlador.gateway;

import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import java.math.BigDecimal;
import java.util.List;

public interface GatewayCuenta {
    List<Cuenta> consultarPorCliente(Sesion sesion);
    Cuenta abrirCuentaPropia(Sesion sesion, TipoCuenta tipo);
    BigDecimal consultarSaldo(Sesion sesion, String numeroCuenta);
}
