package com.starbank.controlador.gateway;

import com.starbank.configuracion.ConfiguracionServicios;

public class GatewayRegistroLocal implements GatewayRegistro {
    private final ConfiguracionServicios config;
    public GatewayRegistroLocal(ConfiguracionServicios config) { this.config = config; }
    @Override public void registrar(String identificacion, String nombre, String correo, String telefono, char[] clave) {
        config.obtenerClientes().registrar(identificacion, nombre, correo, telefono, clave);
    }
}
