package com.starbank.servidor;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.starbank.configuracion.ConfiguracionMemoria;
import org.junit.jupiter.api.*;

import javax.net.ssl.*;
import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.security.KeyStore;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ServidorHttpsTest {
    private File ks;
    private final String pass = "changeit";

    @BeforeEach
    void crearKeystore() throws Exception {
        String keytool = System.getenv("JAVA_HOME") == null ? "keytool" : System.getenv("JAVA_HOME") + "/bin/keytool";
        ks = Files.createTempFile("starbank-test-", ".p12").toFile();
        ks.delete();
        Process p = new ProcessBuilder(keytool, "-genkeypair", "-alias", "starbank", "-keyalg", "RSA", "-keysize", "2048",
                "-storetype", "PKCS12", "-keystore", ks.getAbsolutePath(), "-validity", "1",
                "-storepass", pass, "-keypass", pass, "-dname", "CN=localhost, OU=Test, O=StarBank, L=Local, ST=Local, C=CO",
                "-ext", "SAN=dns:localhost,ip:127.0.0.1")
                .redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes());
        int code = p.waitFor();
        assumeTrue(code == 0 && ks.exists(), "keytool no disponible: " + out);
    }

    @AfterEach
    void limpiar() { if (ks != null) ks.delete(); }

    @Test
    void servidorHttpsRespondeConCertificadoConfiable() throws Exception {
        SSLContext serverCtx = sslContext(ks, pass);
        ConfiguracionMemoria config = new ConfiguracionMemoria();
        config.obtenerClientes().registrar("C001", "Ana Cliente", "ana@starbank.test", "3000000001", "ClienteUno-21".toCharArray());
        StarBankServidor servidor = new StarBankServidor(config, 0, serverCtx);
        servidor.iniciar();
        try {
            assertTrue(servidor.esHttps());
            SSLContext clientCtx = trustContext(ks, pass);
            HttpClient http = HttpClient.newBuilder().sslContext(clientCtx).connectTimeout(Duration.ofSeconds(5)).build();
            HttpResponse<String> resp = http.send(HttpRequest.newBuilder().uri(URI.create("https://127.0.0.1:" + servidor.obtenerPuerto() + "/api/salud")).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, resp.statusCode());
            JsonObject json = new Gson().fromJson(resp.body(), JsonObject.class);
            assertEquals("ok", json.get("estado").getAsString());

            String body = "{\"correo\":\"ana@starbank.test\",\"clave\":\"ClienteUno-21\"}";
            HttpResponse<String> login = http.send(HttpRequest.newBuilder().uri(URI.create("https://127.0.0.1:" + servidor.obtenerPuerto() + "/api/auth/login"))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, login.statusCode());
        } finally {
            servidor.detener();
        }
    }

    @Test
    void rechazaCertificadoNoConfiable() throws Exception {
        SSLContext serverCtx = sslContext(ks, pass);
        ConfiguracionMemoria config = new ConfiguracionMemoria();
        StarBankServidor servidor = new StarBankServidor(config, 0, serverCtx);
        servidor.iniciar();
        try {
            HttpClient clienteNoConfiable = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            assertThrows(Exception.class, () -> clienteNoConfiable.send(
                    HttpRequest.newBuilder().uri(URI.create("https://127.0.0.1:" + servidor.obtenerPuerto() + "/api/salud")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()));
        } finally {
            servidor.detener();
        }
    }

    @Test
    void rechazaNombreServidorIncorrecto() throws Exception {
        // Certificado válido solo para dns:localhost, sin IP SAN; conectar por 127.0.0.1 debe fallar verificación de hostname.
        String keytool = System.getenv("JAVA_HOME") == null ? "keytool" : System.getenv("JAVA_HOME") + "/bin/keytool";
        File ksHost = Files.createTempFile("starbank-host-", ".p12").toFile();
        ksHost.delete();
        Process p = new ProcessBuilder(keytool, "-genkeypair", "-alias", "starbank", "-keyalg", "RSA", "-keysize", "2048",
                "-storetype", "PKCS12", "-keystore", ksHost.getAbsolutePath(), "-validity", "1",
                "-storepass", pass, "-keypass", pass, "-dname", "CN=localhost, OU=Test, O=StarBank, L=Local, ST=Local, C=CO",
                "-ext", "SAN=dns:localhost")
                .redirectErrorStream(true).start();
        p.getInputStream().readAllBytes();
        assumeTrue(p.waitFor() == 0 && ksHost.exists(), "keytool no disponible");
        try {
            SSLContext serverCtx = sslContext(ksHost, pass);
            StarBankServidor servidor = new StarBankServidor(new ConfiguracionMemoria(), 0, serverCtx);
            servidor.iniciar();
            try {
                HttpClient cliente = HttpClient.newBuilder().sslContext(trustContext(ksHost, pass)).connectTimeout(Duration.ofSeconds(5)).build();
                assertThrows(Exception.class, () -> cliente.send(
                        HttpRequest.newBuilder().uri(URI.create("https://127.0.0.1:" + servidor.obtenerPuerto() + "/api/salud")).GET().build(),
                        HttpResponse.BodyHandlers.ofString()));
            } finally {
                servidor.detener();
            }
        } finally {
            ksHost.delete();
        }
    }

    private static SSLContext sslContext(File ks, String pass) throws Exception {
        KeyStore k = KeyStore.getInstance("PKCS12");
        try (var in = Files.newInputStream(ks.toPath())) { k.load(in, pass.toCharArray()); }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(k, pass.toCharArray());
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(kmf.getKeyManagers(), null, null);
        return ctx;
    }

    private static SSLContext trustContext(File ks, String pass) throws Exception {
        KeyStore k = KeyStore.getInstance("PKCS12");
        try (var in = Files.newInputStream(ks.toPath())) { k.load(in, pass.toCharArray()); }
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(k);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, tmf.getTrustManagers(), null);
        return ctx;
    }
}
