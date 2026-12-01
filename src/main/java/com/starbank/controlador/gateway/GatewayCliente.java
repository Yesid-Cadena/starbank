package com.starbank.controlador.gateway;

import com.starbank.modelo.entidades.Cliente;
import com.starbank.modelo.entidades.Sesion;

public interface GatewayCliente {
    Cliente consultarPerfil(Sesion sesion);
    Cliente actualizarPerfil(Sesion sesion, String nombre, String correo, String telefono);
}
