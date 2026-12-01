package com.starbank.controlador;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.gateway.GatewayAutenticacion;
import com.starbank.controlador.gateway.GatewayAutenticacionLocal;
import com.starbank.excepciones.SesionExpiradaException;
import com.starbank.excepciones.SesionInvalidaException;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Usuario;
import com.starbank.modelo.enumeraciones.Rol;

public class SesionControlador {
    private final GatewayAutenticacion gateway;
    private Sesion sesion;
    private Usuario usuario;
    private volatile java.util.function.Consumer<String> alInvalidarSesion;

    public SesionControlador(ConfiguracionServicios config) {
        this.gateway = new GatewayAutenticacionLocal(config);
    }

    public SesionControlador(GatewayAutenticacion gateway) {
        this.gateway = gateway;
    }

    public void setAlInvalidarSesion(java.util.function.Consumer<String> alInvalidarSesion) { this.alInvalidarSesion = alInvalidarSesion; }

    public synchronized Sesion getSesion() { return sesion; }

    public synchronized void iniciar(Sesion sesion) { this.sesion = sesion; this.usuario = null; }

    public synchronized void iniciar(Sesion sesion, Usuario usuario) { this.sesion = sesion; this.usuario = usuario; }

    public synchronized void cerrar() {
        if (sesion != null) {
            try { gateway.cerrarSesion(sesion.obtenerIdentificador()); } catch (Exception ignorada) {}
            sesion = null;
            usuario = null;
        }
    }

    public synchronized void limpiarLocal() { sesion = null; usuario = null; }

    public void notificarSesionInvalida(Exception e) {
        boolean notificar;
        String mensaje;
        synchronized (this) {
            notificar = sesion != null || usuario != null;
            sesion = null;
            usuario = null;
        }
        mensaje = (e == null || e.getMessage() == null || e.getMessage().isBlank())
                ? "La sesión expiró. Inicie sesión nuevamente." : e.getMessage();
        java.util.function.Consumer<String> cb = alInvalidarSesion;
        if (notificar && cb != null) {
            javax.swing.SwingUtilities.invokeLater(() -> cb.accept(mensaje));
        }
    }

    public synchronized Usuario usuarioActual() {
        if (sesion == null) throw new SesionInvalidaException("No hay sesión activa.");
        if (usuario != null) return usuario;
        try {
            usuario = gateway.obtenerUsuario(sesion.obtenerIdentificador());
            return usuario;
        } catch (SesionExpiradaException | SesionInvalidaException e) {
            Sesion s = sesion;
            sesion = null;
            usuario = null;
            if (s != null) {
                String mensaje = e.getMessage() == null ? "La sesión expiró. Inicie sesión nuevamente." : e.getMessage();
                java.util.function.Consumer<String> cb = alInvalidarSesion;
                if (cb != null) javax.swing.SwingUtilities.invokeLater(() -> cb.accept(mensaje));
            }
            throw e;
        }
    }

    public synchronized Rol rolActual() { return usuarioActual().obtenerRol(); }
    public synchronized boolean haySesion() { return sesion != null; }

    public synchronized boolean vigente(Sesion esperada) { return esperada != null && sesion == esperada; }

    public synchronized void notificarSesionInvalida(Exception e, Sesion esperada) {
        if (vigente(esperada)) notificarSesionInvalida(e);
    }
}
