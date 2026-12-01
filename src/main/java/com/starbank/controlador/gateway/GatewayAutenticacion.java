package com.starbank.controlador.gateway;

import com.starbank.modelo.entidades.Usuario;

public interface GatewayAutenticacion {
    ResultadoLogin iniciarSesion(String correo, char[] clave);
    void cerrarSesion(String tokenSesion);
    Usuario obtenerUsuario(String tokenSesion);
    ResultadoLogin cambiarClave(String tokenSesion, char[] claveActual, char[] claveNueva);
}
