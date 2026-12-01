package com.starbank.controlador;

import com.starbank.controlador.gateway.GatewayAutenticacion;
import com.starbank.controlador.gateway.ResultadoLogin;
import com.starbank.excepciones.SesionExpiradaException;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Usuario;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SesionControladorTest {
    @Test
    void notificaYlimpiaSesionExpirada() throws Exception {
        GatewayAutenticacion gateway = new GatewayAutenticacion() {
            @Override public ResultadoLogin iniciarSesion(String correo, char[] clave) { return null; }
            @Override public void cerrarSesion(String tokenSesion) { }
            @Override public Usuario obtenerUsuario(String tokenSesion) { throw new SesionExpiradaException("La sesión expiró."); }
            @Override public ResultadoLogin cambiarClave(String tokenSesion, char[] claveActual, char[] claveNueva) { return null; }
        };
        SesionControlador ctrl = new SesionControlador(gateway);
        Sesion sesion = new Sesion("tok1", "C001", LocalDateTime.now(), LocalDateTime.now(), LocalDateTime.now().plusMinutes(15), true);
        ctrl.iniciar(sesion);
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> msg = new AtomicReference<>();
        ctrl.setAlInvalidarSesion(m -> { msg.set(m); latch.countDown(); });
        assertThrows(SesionExpiradaException.class, ctrl::usuarioActual);
        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertFalse(ctrl.haySesion());
        assertNotNull(msg.get());
    }

    @Test
    void notificarSesionInvalidaLimpiaLocal() throws Exception {
        GatewayAutenticacion gateway = new GatewayAutenticacion() {
            @Override public ResultadoLogin iniciarSesion(String correo, char[] clave) { return null; }
            @Override public void cerrarSesion(String tokenSesion) { }
            @Override public Usuario obtenerUsuario(String tokenSesion) { return null; }
            @Override public ResultadoLogin cambiarClave(String tokenSesion, char[] claveActual, char[] claveNueva) { return null; }
        };
        SesionControlador ctrl = new SesionControlador(gateway);
        ctrl.iniciar(new Sesion("tok2", "C001", LocalDateTime.now(), LocalDateTime.now(), LocalDateTime.now().plusMinutes(15), true));
        CountDownLatch latch = new CountDownLatch(1);
        ctrl.setAlInvalidarSesion(m -> latch.countDown());
        ctrl.notificarSesionInvalida(new SesionExpiradaException("expirada"));
        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertFalse(ctrl.haySesion());
    }
}
