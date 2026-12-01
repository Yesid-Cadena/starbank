package com.starbank.controlador.gateway;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.modelo.entidades.Cliente;
import com.starbank.modelo.entidades.Sesion;

public class GatewayClienteLocal implements GatewayCliente {
    private final ConfiguracionServicios config;
    public GatewayClienteLocal(ConfiguracionServicios config) { this.config = config; }
    @Override public Cliente consultarPerfil(Sesion sesion) { return config.obtenerClientes().consultarPerfil(sesion); }
    @Override public Cliente actualizarPerfil(Sesion sesion, String nombre, String correo, String telefono) {
        return config.obtenerClientes().actualizarPerfil(sesion, nombre, correo, telefono);
    }
}
