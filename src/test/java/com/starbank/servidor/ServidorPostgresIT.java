package com.starbank.servidor;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.starbank.configuracion.ConexionPostgres;
import com.starbank.configuracion.ConfiguracionPostgres;
import org.junit.jupiter.api.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ServidorPostgresIT {
    private ConfiguracionPostgres config;
    private StarBankServidor servidor;
    private HttpClient http;
    private String base;
    private final Gson gson = new Gson();

    @BeforeEach
    void setUp() throws Exception {
        String url = System.getenv("STARBANK_DB_TEST_URL");
        String user = System.getenv("STARBANK_DB_TEST_USER");
        String pass = System.getenv("STARBANK_DB_TEST_PASSWORD");
        assumeTrue(url != null && url.contains("test") && user != null && pass != null, "Variables STARBANK_DB_TEST_* no configuradas");
        config = new ConfiguracionPostgres(new ConexionPostgres(url, user, pass));
        config.inicializarEsquema();
        config.verificarConexion();
        // crear usuario de prueba aislado
        String id = "ITSRV001";
        try { config.crearAdministrador(id, "Admin Servidor IT", "admin-srv-it@starbank.test", "3000000098", "AdminSrv-21".toCharArray()); } catch (Exception ignored) {}
        servidor = new StarBankServidor(config, 0);
        servidor.iniciar();
        base = "http://127.0.0.1:" + servidor.obtenerPuerto();
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterEach
    void tearDown() {
        if (servidor != null) servidor.detener();
    }

    @Test
    void servidorConPostgresRespondeYAutentica() throws Exception {
        HttpResponse<String> salud = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/salud")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, salud.statusCode());
        String body = "{\"correo\":\"admin-srv-it@starbank.test\",\"clave\":\"AdminSrv-21\"}";
        HttpResponse<String> login = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/auth/login"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, login.statusCode(), login.body());
        JsonObject json = gson.fromJson(login.body(), JsonObject.class);
        assertNotNull(json.get("tokenSesion"));
        assertEquals("ADMINISTRADOR", json.get("usuario").getAsJsonObject().get("rol").getAsString());
    }
}
