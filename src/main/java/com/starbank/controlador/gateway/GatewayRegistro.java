package com.starbank.controlador.gateway;

public interface GatewayRegistro {
    void registrar(String identificacion, String nombre, String correo, String telefono, char[] clave);
}
