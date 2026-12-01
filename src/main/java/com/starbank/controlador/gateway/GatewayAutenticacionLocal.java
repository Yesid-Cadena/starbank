package com.starbank.controlador.gateway;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Usuario;

public class GatewayAutenticacionLocal implements GatewayAutenticacion {
    private final ConfiguracionServicios config;
    public GatewayAutenticacionLocal(ConfiguracionServicios config) { this.config = config; }
    @Override public ResultadoLogin iniciarSesion(String correo, char[] clave) {
        Sesion sesion = config.obtenerAutenticacion().iniciarSesion(correo, clave);
        Usuario usuario = config.obtenerAutorizacion().exigirUsuario(sesion.obtenerIdentificador());
        return new ResultadoLogin(sesion, usuario);
    }
    @Override public void cerrarSesion(String tokenSesion) { config.obtenerAutenticacion().cerrarSesion(tokenSesion); }
    @Override public Usuario obtenerUsuario(String tokenSesion) { return config.obtenerAutorizacion().exigirUsuario(tokenSesion); }
    @Override public ResultadoLogin cambiarClave(String tokenSesion, char[] claveActual, char[] claveNueva) {
        Sesion nuevaSesion = config.obtenerAutenticacion().cambiarClave(tokenSesion, claveActual, claveNueva);
        Usuario usuario = config.obtenerAutorizacion().exigirUsuario(nuevaSesion.obtenerIdentificador());
        return new ResultadoLogin(nuevaSesion, usuario);
    }
}
