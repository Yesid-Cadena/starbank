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
        assumeTrue(url != null && url.matches("jdbc:postgresql://(?:localhost|127\\.0\\.0\\.1):5432/starbank_test(?:\\?.*)?")
                && user != null && pass != null, "Configure STARBANK_DB_TEST_* para starbank_test local.");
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

    @Test
    void endpointsBancaYAdminFuncionanConPostgresReal() throws Exception {
        String adminTok = loginToken("admin-srv-it@starbank.test", "AdminSrv-21");
        String suf = String.valueOf(System.currentTimeMillis());
        String idCli = "ITC" + suf.substring(suf.length() - 6);
        String correo = "itcli" + suf + "@starbank.test";
        HttpResponse<String> reg = post("/api/clientes/registro", null, "{\"identificacion\":\"" + idCli + "\",\"nombre\":\"Cliente IT\",\"correo\":\"" + correo + "\",\"telefono\":\"3001112233\",\"clave\":\"ClienteIt-21\"}");
        assertEquals(201, reg.statusCode(), reg.body());
        String cliTok = loginToken(correo, "ClienteIt-21");

        HttpResponse<String> cta = post("/api/cuentas", cliTok, "{\"tipo\":\"AHORROS\"}");
        assertEquals(201, cta.statusCode(), cta.body());
        String num = gson.fromJson(cta.body(), JsonObject.class).get("numero").getAsString();
        assertEquals(201, post("/api/transacciones/depositos", cliTok, "{\"numeroCuenta\":\"" + num + "\",\"monto\":\"12000.00\",\"descripcion\":\"Dep IT\"}").statusCode());
        HttpResponse<String> saldo = get("/api/cuentas/" + num + "/saldo", cliTok);
        assertEquals(200, saldo.statusCode(), saldo.body());
        assertEquals(new java.math.BigDecimal("12000.00"), new java.math.BigDecimal(gson.fromJson(saldo.body(), JsonObject.class).get("saldo").getAsString()));

        assertEquals(200, get("/api/admin/resumen", adminTok).statusCode());
        assertEquals(200, get("/api/admin/clientes", adminTok).statusCode());
        assertEquals(200, get("/api/admin/cuentas", adminTok).statusCode());
        assertEquals(200, get("/api/admin/transacciones", adminTok).statusCode());
        assertEquals(200, get("/api/admin/auditoria", adminTok).statusCode());

        assertEquals(200, post("/api/admin/cuentas/" + num + "/bloquear", adminTok, null).statusCode());
        assertEquals("BLOQUEADA", gson.fromJson(get("/api/admin/cuentas/" + num, adminTok).body(), JsonObject.class).get("estado").getAsString());
        assertEquals(200, post("/api/admin/cuentas/" + num + "/desbloquear", adminTok, null).statusCode());
        assertEquals(403, get("/api/admin/resumen", cliTok).statusCode());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder().uri(URI.create(base + path)).GET();
        if (token != null) b.header("Authorization", "Bearer " + token);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String token, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder().uri(URI.create(base + path)).header("Content-Type", "application/json");
        if (json == null) b.POST(HttpRequest.BodyPublishers.noBody()); else b.POST(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) b.header("Authorization", "Bearer " + token);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String loginToken(String correo, String clave) throws Exception {
        HttpResponse<String> login = post("/api/auth/login", null, "{\"correo\":\"" + correo + "\",\"clave\":\"" + clave + "\"}");
        assertEquals(200, login.statusCode(), login.body());
        return gson.fromJson(login.body(), JsonObject.class).get("tokenSesion").getAsString();
    }
}
