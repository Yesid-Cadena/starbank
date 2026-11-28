package com.starbank.controlador;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.gateway.GatewayAutenticacion;
import com.starbank.controlador.gateway.GatewayAutenticacionLocal;
import com.starbank.controlador.gateway.ResultadoLogin;
import com.starbank.excepciones.AutenticacionException;
import com.starbank.excepciones.SesionExpiradaException;
import com.starbank.excepciones.SesionInvalidaException;
import com.starbank.modelo.enumeraciones.Rol;
import java.util.function.Consumer;

public class LoginControlador {
    private final GatewayAutenticacion gateway;
    private final SesionControlador sesionControlador;
    private final LoginVista vista;
    private final Consumer<Rol> navegacionPorRol;
    private boolean procesando;

    public LoginControlador(ConfiguracionServicios config, SesionControlador sesionControlador, LoginVista vista, Consumer<Rol> navegacionPorRol) {
        this(new GatewayAutenticacionLocal(config), sesionControlador, vista, navegacionPorRol);
    }

    public LoginControlador(GatewayAutenticacion gateway, SesionControlador sesionControlador, LoginVista vista, Consumer<Rol> navegacionPorRol) {
        this.gateway = gateway;
        this.sesionControlador = sesionControlador;
        this.vista = vista;
        this.navegacionPorRol = navegacionPorRol;
    }

    public synchronized boolean iniciarSesion(String correo, char[] clave) {
        if (procesando) return false;
        if (correo == null || correo.isBlank() || clave == null || clave.length == 0) {
            vista.mostrarError("Correo y contraseña son obligatorios.");
            return false;
        }
        procesando = true;
        vista.mostrarCargando(true);
        try {
            ResultadoLogin resultado = gateway.iniciarSesion(correo, clave);
            sesionControlador.iniciar(resultado.sesion(), resultado.usuario());
            vista.limpiarClave();
            vista.mostrarExito("Bienvenido.");
            navegacionPorRol.accept(resultado.usuario().obtenerRol());
            return true;
        } catch (AutenticacionException e) {
            vista.limpiarClave();
            vista.mostrarError(e.getMessage());
            return false;
        } catch (Exception e) {
            vista.limpiarClave();
            vista.mostrarError("No se pudo iniciar sesión: " + e.getMessage());
            return false;
        } finally {
            procesando = false;
            vista.mostrarCargando(false);
        }
    }
}
