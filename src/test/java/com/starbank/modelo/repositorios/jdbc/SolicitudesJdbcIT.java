package com.starbank.modelo.repositorios.jdbc;

import com.starbank.configuracion.*;
import com.starbank.excepciones.RegistroDuplicadoException;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import org.junit.jupiter.api.*;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class SolicitudesJdbcIT {
    private ConexionPostgres conexion;
    private ConfiguracionPostgres config;
    private String admin, cliente;

    @BeforeEach void preparar() {
        String url = System.getenv("STARBANK_DB_TEST_URL");
        assumeTrue(url != null && url.matches("jdbc:postgresql://(?:localhost|127\\.0\\.0\\.1):5432/starbank_test(?:\\?.*)?"),
                "Se requiere PostgreSQL local starbank_test.");
        conexion = new ConexionPostgres(url, System.getenv("STARBANK_DB_TEST_USER"), System.getenv("STARBANK_DB_TEST_PASSWORD"));
        config = new ConfiguracionPostgres(conexion); config.inicializarEsquema();
        String suf = UUID.randomUUID().toString();
        char[] clave = "Prueba-solicitud-21".toCharArray();
        config.crearAdministrador("a" + suf, "Admin prueba", "a" + suf + "@test.local", "3000000001", clave);
        config.obtenerClientes().registrar("c" + suf, "Cliente prueba", "c" + suf + "@test.local", "3000000002", clave);
        admin = config.obtenerAutenticacion().iniciarSesion("a" + suf + "@test.local", clave.clone()).obtenerIdentificador();
        cliente = config.obtenerAutenticacion().iniciarSesion("c" + suf + "@test.local", clave.clone()).obtenerIdentificador();
    }

    @Test void esquemaIdempotenteYPersistenciaAlReconstruirServicios() {
        var s = config.obtenerSolicitudes().crear(cliente, "Consulta", "Texto que persiste");
        config.obtenerSolicitudes().cambiarEstado(admin, s.identificador(), EstadoSolicitud.EN_ATENCION, 0);
        config.obtenerSolicitudes().responder(admin, s.identificador(), "Respuesta persistida", 1);
        config.obtenerSolicitudes().cambiarEstado(admin, s.identificador(), EstadoSolicitud.RESUELTA, 2);
        var esperado = config.obtenerSolicitudes().propia(cliente, s.identificador());
        var reiniciada = new ConfiguracionPostgres(conexion);
        reiniciada.inicializarEsquema();
        var repo = new SolicitudRepositorioJdbc(reiniciada.obtenerUnidadTrabajo());
        var actual = repo.buscar(s.identificador()).orElseThrow();
        assertEquals(esperado, actual);
        assertEquals(4, actual.historial().size());
        assertEquals("Respuesta persistida", actual.historial().get(2).respuesta());
    }

    @Test void actualizacionConcurrenteNoPierdeHistorial() throws Exception {
        var s = config.obtenerSolicitudes().crear(cliente, "Consulta", "Concurrente");
        var inicio = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> tomar = () -> {
                inicio.await();
                try { config.obtenerSolicitudes().cambiarEstado(admin, s.identificador(), EstadoSolicitud.EN_ATENCION, 0); return 1; }
                catch (RegistroDuplicadoException e) { return 0; }
            };
            var a = pool.submit(tomar); var b = pool.submit(tomar); inicio.countDown();
            assertEquals(1, a.get(10, TimeUnit.SECONDS) + b.get(10, TimeUnit.SECONDS));
        }
        assertEquals(2, config.obtenerSolicitudes().propia(cliente, s.identificador()).historial().size());
    }

    @Test void auditoriaDeSolicitudEsAtomicaYRechazosPersisten() {
        var s = config.obtenerSolicitudes().crear(cliente, "Consulta", "Atomicidad");
        long exitososAntes = auditorias().stream()
                .filter(r -> "SOLICITUD_ESTADO".equals(r.obtenerTipoActividad()) && "EXITOSO".equals(r.obtenerResultado()) && s.identificador().equals(r.obtenerRecursoAfectado()))
                .count();
        assertThrows(RegistroDuplicadoException.class, () -> config.obtenerSolicitudes().cambiarEstado(admin, s.identificador(), EstadoSolicitud.EN_ATENCION, 99));
        long exitososDespues = auditorias().stream()
                .filter(r -> "SOLICITUD_ESTADO".equals(r.obtenerTipoActividad()) && "EXITOSO".equals(r.obtenerResultado()) && s.identificador().equals(r.obtenerRecursoAfectado()))
                .count();
        assertEquals(exitososAntes, exitososDespues, "Un cambio rechazado por versión no debe registrar auditoría exitosa");

        String suf = UUID.randomUUID().toString();
        char[] clave = "Prueba-solicitud-21".toCharArray();
        config.crearAdministrador("b" + suf, "Admin 2", "b" + suf + "@test.local", "3000000003", clave);
        String admin2 = config.obtenerAutenticacion().iniciarSesion("b" + suf + "@test.local", clave.clone()).obtenerIdentificador();
        config.obtenerSolicitudes().cambiarEstado(admin, s.identificador(), EstadoSolicitud.EN_ATENCION, 0);
        assertThrows(com.starbank.excepciones.AccesoDenegadoException.class, () -> config.obtenerSolicitudes().responder(admin2, s.identificador(), "no", 1));
        boolean rechazoPersistido = auditorias().stream()
                .anyMatch(r -> "ACCESO_NO_AUTORIZADO".equals(r.obtenerTipoActividad()) && "RECHAZADO".equals(r.obtenerResultado()) && s.identificador().equals(r.obtenerRecursoAfectado()));
        assertTrue(rechazoPersistido, "La auditoría de rechazo debe persistir aunque la operación de negocio se revierta");
    }

    private java.util.List<com.starbank.modelo.entidades.RegistroActividad> auditorias() {
        return config.obtenerAuditoria().listar(config.obtenerSesiones().validar(admin), config.obtenerAutorizacion());
    }
}
