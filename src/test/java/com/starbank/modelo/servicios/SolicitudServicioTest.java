package com.starbank.modelo.servicios;

import com.starbank.excepciones.*;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import com.starbank.soporte.BancoPrueba;
import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class SolicitudServicioTest extends BancoPrueba {
    private final SolicitudServicio servicio = configuracion.obtenerSolicitudes();
    private final String ana = iniciarSesionId("ana@example.com");
    private final String luis = iniciarSesionId("luis@example.com");
    private final String admin = sesionAdmin.obtenerIdentificador();

    @Test void creaConsultaYProtegePropiedad() {
        var s = servicio.crear(ana, "Consulta", "Necesito aclarar un movimiento.");
        assertEquals("001", s.identificacionCliente());
        assertEquals(EstadoSolicitud.REGISTRADA, s.estado());
        assertEquals(s, servicio.propia(ana, s.identificador()));
        assertEquals(1, servicio.propias(ana).size());
        assertTrue(servicio.propias(luis).isEmpty());
        assertThrows(AccesoDenegadoException.class, () -> servicio.propia(luis, s.identificador()));
        assertThrows(AccesoDenegadoException.class, () -> servicio.listar(ana));
        assertThrows(AccesoDenegadoException.class, () -> servicio.crear(admin, "Consulta", "Texto"));
        assertTrue(auditoria.listar(sesionAdmin, autorizacion).stream()
                .anyMatch(a -> a.obtenerTipoActividad().equals("ACCESO_NO_AUTORIZADO") && a.obtenerRecursoAfectado().equals(s.identificador())));
    }

    @Test void conservaRespuestasYTransicionesSinRetrocesos() {
        var s = servicio.crear(ana, "Consulta", "Consulta de prueba");
        String id = s.identificador();
        assertThrows(OperacionRechazadaException.class, () -> servicio.responder(admin, id, "Respuesta", 0));
        assertThrows(OperacionRechazadaException.class, () -> servicio.cambiarEstado(admin, id, EstadoSolicitud.RESUELTA, 0));
        servicio.cambiarEstado(admin, id, EstadoSolicitud.EN_ATENCION, 0);
        servicio.responder(admin, id, "Primera respuesta", 1);
        servicio.responder(admin, id, "Aclaración adicional", 2);
        var finalizada = servicio.cambiarEstado(admin, id, EstadoSolicitud.RESUELTA, 3);
        assertEquals(5, finalizada.historial().size());
        assertEquals("Primera respuesta", servicio.propia(ana, id).historial().get(2).respuesta());
        assertThrows(OperacionRechazadaException.class, () -> servicio.cambiarEstado(admin, id, EstadoSolicitud.EN_ATENCION, 4));
        assertThrows(OperacionRechazadaException.class, () -> servicio.responder(admin, id, "Reescribir", 4));
        assertEquals(5, auditoria.listar(sesionAdmin, autorizacion).stream().filter(a -> id.equals(a.obtenerRecursoAfectado())).count());
    }

    @Test void rechazaDatosInvalidosYSesionesInvalidas() {
        assertThrows(ValidacionException.class, () -> servicio.crear(ana, "", "Texto"));
        assertThrows(ValidacionException.class, () -> servicio.crear(ana, "Consulta", " "));
        assertThrows(ValidacionException.class, () -> servicio.crear(ana, "x".repeat(81), "Texto"));
        assertThrows(ValidacionException.class, () -> servicio.crear(ana, "Consulta", "x".repeat(4001)));
        assertThrows(RegistroNoEncontradoException.class, () -> servicio.propia(ana, "inexistente"));
        sesiones.invalidar(ana);
        assertThrows(SesionInvalidaException.class, () -> servicio.propias(ana));
    }

    @Test void asignacionYVersionEvitanSobrescribirAtencionConcurrente() throws Exception {
        configuracion.crearAdministrador("admin2", "Otro admin", "otro@example.com", "3000000003", CLAVE_TEXTO.toCharArray());
        String otro = iniciarSesionId("otro@example.com");
        var s = servicio.crear(ana, "Consulta", "Texto");
        var inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> tomar(inicio, admin, s.identificador()));
            var b = executor.submit(() -> tomar(inicio, otro, s.identificador()));
            inicio.countDown();
            assertEquals(1, a.get(5, TimeUnit.SECONDS) + b.get(5, TimeUnit.SECONDS));
        }
        var actual = servicio.consultar(admin, s.identificador());
        String ajeno = actual.administradorAsignado().equals("admin") ? otro : admin;
        assertThrows(AccesoDenegadoException.class, () -> servicio.responder(ajeno, s.identificador(), "Texto", 1));
        assertEquals(2, actual.historial().size());
    }

    private int tomar(CountDownLatch inicio, String token, String id) throws Exception {
        inicio.await();
        try { servicio.cambiarEstado(token, id, EstadoSolicitud.EN_ATENCION, 0); return 1; }
        catch (RegistroDuplicadoException e) { return 0; }
    }
}
