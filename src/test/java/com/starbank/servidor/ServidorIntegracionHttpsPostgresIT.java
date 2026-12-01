package com.starbank.servidor;

import com.starbank.api.dto.ReporteFiltros;
import com.starbank.cliente.remoto.*;
import com.starbank.configuracion.ConexionPostgres;
import com.starbank.configuracion.ConfiguracionPostgres;
import com.starbank.controlador.gateway.*;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import com.starbank.modelo.enumeraciones.TipoReporte;
import org.junit.jupiter.api.Test;

import javax.net.ssl.*;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ServidorIntegracionHttpsPostgresIT {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @Test
    void flujoIntegralHttpsPostgresConReinicioYSesionesIndependientes() throws Exception {
        String dbUrl = System.getenv("STARBANK_DB_TEST_URL");
        String dbUser = System.getenv("STARBANK_DB_TEST_USER");
        String dbPass = System.getenv("STARBANK_DB_TEST_PASSWORD");
        assumeTrue(dbUrl != null && dbUrl.matches("jdbc:postgresql://(?:localhost|127\\.0\\.0\\.1):5432/starbank_test(?:\\?.*)?")
                && dbUser != null && dbPass != null, "Configure STARBANK_DB_TEST_* para starbank_test local.");

        String ksPath = System.getenv("STARBANK_TLS_KEYSTORE");
        String ksPass = System.getenv("STARBANK_TLS_CLAVE");
        String tsPath = System.getenv("STARBANK_TLS_TRUSTSTORE");
        String tsPass = System.getenv("STARBANK_TLS_TRUSTSTORE_CLAVE");
        String tsTipo = System.getenv().getOrDefault("STARBANK_TLS_TRUSTSTORE_TIPO", "PKCS12");
        String ksTipo = System.getenv().getOrDefault("STARBANK_TLS_TIPO", "PKCS12");
        assumeTrue(ksPath != null && ksPass != null && tsPath != null && tsPass != null, "Configure STARBANK_TLS_* para HTTPS.");
        assumeTrue(Files.exists(Path.of(ksPath)) && Files.exists(Path.of(tsPath)), "No se encontraron keystore/truststore TLS.");

        SSLContext serverSsl = sslServidor(Path.of(ksPath), ksPass.toCharArray(), ksTipo);
        SSLContext clientSsl = sslCliente(Path.of(tsPath), tsPass.toCharArray(), tsTipo);
        HttpClient http = HttpClient.newBuilder().sslContext(clientSsl).connectTimeout(Duration.ofSeconds(5)).build();

        String suf = String.valueOf(System.nanoTime());
        String suf6 = suf.substring(suf.length() - 6);
        String adminId = "ITAI" + suf6;
        String adminCorreo = "it-admin-" + suf + "@starbank.test";
        String adminClave = "AdminIt-21A";
        String idA = "ITCA" + suf6;
        String idB = "ITCB" + suf6;
        String correoA = "it-a-" + suf + "@starbank.test";
        String correoB = "it-b-" + suf + "@starbank.test";
        String claveCliente = "ClienteIt-21A";

        ConfiguracionPostgres config = nuevaConfig(dbUrl, dbUser, dbPass);
        try { config.crearAdministrador(adminId, "Admin Integracion", adminCorreo, "3000000097", adminClave.toCharArray()); } catch (Exception ignored) {}

        String numeroA;
        String numeroB;
        String idTransferencia;
        String idSolicitud;

        StarBankServidor servidor = new StarBankServidor(config, 0, serverSsl);
        servidor.iniciar();
        try {
            String base = "https://127.0.0.1:" + servidor.obtenerPuerto();
            assertTrue(servidor.esHttps());

            HttpResponse<String> salud = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/salud")).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, salud.statusCode());

            HttpClient noConfiable = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            assertThrows(Exception.class, () -> noConfiable.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/salud")).GET().build(), HttpResponse.BodyHandlers.ofString()));

            GatewayAutenticacionRemoto auth = new GatewayAutenticacionRemoto(base, http);
            GatewayRegistroRemoto registro = new GatewayRegistroRemoto(base, http);
            GatewayCuentaRemoto cuentas = new GatewayCuentaRemoto(base, http);
            GatewayTransaccionRemoto txs = new GatewayTransaccionRemoto(base, http);
            GatewaySolicitudRemoto solicitudes = new GatewaySolicitudRemoto(base, http);
            GatewayAdminRemoto adminGw = new GatewayAdminRemoto(base, http);
            GatewayReporteRemoto reportes = new GatewayReporteRemoto(base, http);

            registro.registrar(idA, "Cliente A IT", correoA, "3001112201", claveCliente.toCharArray());
            registro.registrar(idB, "Cliente B IT", correoB, "3001112202", claveCliente.toCharArray());

            Sesion sesionA = auth.iniciarSesion(correoA, claveCliente.toCharArray()).sesion();
            Sesion sesionB = auth.iniciarSesion(correoB, claveCliente.toCharArray()).sesion();
            Sesion sesionAdmin = auth.iniciarSesion(adminCorreo, adminClave.toCharArray()).sesion();
            String tokA = sesionA.obtenerIdentificador();
            String tokB = sesionB.obtenerIdentificador();
            String tokAdmin = sesionAdmin.obtenerIdentificador();

            assertNotEquals(tokA, tokB);

            var ctaA = cuentas.abrirCuentaPropia(sesionA, TipoCuenta.AHORROS);
            var ctaB = cuentas.abrirCuentaPropia(sesionB, TipoCuenta.AHORROS);
            numeroA = ctaA.obtenerNumeroCuenta();
            numeroB = ctaB.obtenerNumeroCuenta();

            txs.depositar(sesionA, numeroA, new BigDecimal("50000.00"), "Deposito A");
            txs.depositar(sesionB, numeroB, new BigDecimal("30000.00"), "Deposito B");
            Transaccion transfer = txs.transferir(sesionA, numeroA, numeroB, new BigDecimal("10000.00"), "Transferencia integral");
            idTransferencia = transfer.obtenerIdentificador();
            assertNotNull(idTransferencia);

            assertEquals(new BigDecimal("40000.00"), cuentas.consultarSaldo(sesionA, numeroA));
            assertEquals(new BigDecimal("40000.00"), cuentas.consultarSaldo(sesionB, numeroB));

            var solicitudA = solicitudes.crear(tokA, "Consulta integral", "Necesito soporte de prueba");
            idSolicitud = solicitudA.identificador();
            var tomada = solicitudes.cambiarEstado(tokAdmin, idSolicitud, EstadoSolicitud.EN_ATENCION, solicitudA.version());
            solicitudes.responder(tokAdmin, idSolicitud, "Respuesta admin", tomada.version());
            var resuelta = solicitudes.cambiarEstado(tokAdmin, idSolicitud, EstadoSolicitud.RESUELTA,
                    solicitudes.consultar(tokAdmin, idSolicitud).version());
            assertEquals("RESUELTA", resuelta.estado());
            var vistaCliente = solicitudes.propia(tokA, idSolicitud);
            assertEquals("RESUELTA", vistaCliente.estado());
            assertTrue(vistaCliente.historial().size() >= 3);

            var filtro = new ReporteFiltros(null, null, null, null);
            var rClientes = reportes.generar(tokAdmin, TipoReporte.CLIENTES, filtro);
            var rCuentas = reportes.generar(tokAdmin, TipoReporte.CUENTAS, filtro);
            var rTrans = reportes.generar(tokAdmin, TipoReporte.TRANSACCIONES, filtro);
            var rAct = reportes.generar(tokAdmin, TipoReporte.ACTIVIDAD, filtro);
            assertTrue(rClientes.filas().stream().anyMatch(f -> f.contains(correoA)));
            assertTrue(rClientes.filas().stream().anyMatch(f -> f.contains(correoB)));
            assertTrue(rCuentas.filas().stream().anyMatch(f -> f.contains(numeroA)));
            assertTrue(rCuentas.filas().stream().anyMatch(f -> f.contains(numeroB)));
            assertTrue(rTrans.filas().stream().anyMatch(f -> f.contains(idTransferencia)));
            assertTrue(rTrans.montos().get("TRANSFERENCIA completadas (COP)").compareTo(new BigDecimal("10000.00")) >= 0);
            assertFalse(rAct.filas().isEmpty());

            assertThrows(Exception.class, () -> reportes.generar(tokA, TipoReporte.CLIENTES, filtro));
            assertFalse(adminGw.listarAuditoria(sesionAdmin).isEmpty());
            assertTrue(solicitudes.propias(tokA).stream().anyMatch(s -> s.identificador().equals(idSolicitud)));
        } finally {
            servidor.detener();
        }

        ConfiguracionPostgres config2 = nuevaConfig(dbUrl, dbUser, dbPass);
        StarBankServidor servidor2 = new StarBankServidor(config2, 0, serverSsl);
        servidor2.iniciar();
        try {
            String base2 = "https://127.0.0.1:" + servidor2.obtenerPuerto();
            GatewayAutenticacionRemoto auth2 = new GatewayAutenticacionRemoto(base2, http);
            GatewayCuentaRemoto cuentas2 = new GatewayCuentaRemoto(base2, http);
            GatewaySolicitudRemoto solicitudes2 = new GatewaySolicitudRemoto(base2, http);
            GatewayReporteRemoto reportes2 = new GatewayReporteRemoto(base2, http);

            Sesion sesionA2 = auth2.iniciarSesion(correoA, claveCliente.toCharArray()).sesion();
            Sesion sesionAdmin2 = auth2.iniciarSesion(adminCorreo, adminClave.toCharArray()).sesion();
            Sesion sesionB2 = auth2.iniciarSesion(correoB, claveCliente.toCharArray()).sesion();
            assertEquals(new BigDecimal("40000.00"), cuentas2.consultarSaldo(sesionA2, numeroA));
            assertEquals(new BigDecimal("40000.00"), cuentas2.consultarSaldo(sesionB2, numeroB));

            assertTrue(solicitudes2.propias(sesionA2.obtenerIdentificador()).stream().anyMatch(s -> idSolicitud.equals(s.identificador()) && "RESUELTA".equals(s.estado())));
            var r = reportes2.generar(sesionAdmin2.obtenerIdentificador(), TipoReporte.TRANSACCIONES, new ReporteFiltros(null, null, null, null));
            assertTrue(r.filas().stream().anyMatch(f -> f.contains(idTransferencia)));
        } finally {
            servidor2.detener();
        }
    }

    private static ConfiguracionPostgres nuevaConfig(String url, String user, String pass) {
        ConfiguracionPostgres config = new ConfiguracionPostgres(new ConexionPostgres(url, user, pass));
        config.inicializarEsquema();
        config.verificarConexion();
        return config;
    }

    private static SSLContext sslServidor(Path ks, char[] pass, String tipo) throws Exception {
        KeyStore k = KeyStore.getInstance(tipo);
        try (var in = Files.newInputStream(ks)) { k.load(in, pass); }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(k, pass);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(kmf.getKeyManagers(), null, null);
        return ctx;
    }

    private static SSLContext sslCliente(Path ts, char[] pass, String tipo) throws Exception {
        KeyStore k = KeyStore.getInstance(tipo);
        try (var in = Files.newInputStream(ts)) { k.load(in, pass); }
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(k);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, tmf.getTrustManagers(), null);
        return ctx;
    }
}
