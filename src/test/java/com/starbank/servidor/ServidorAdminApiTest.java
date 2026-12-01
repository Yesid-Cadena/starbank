package com.starbank.servidor;

import com.google.gson.*;
import com.starbank.configuracion.ConfiguracionMemoria;
import com.starbank.modelo.entidades.Sesion;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class ServidorAdminApiTest {
    private ConfiguracionMemoria config;
    private StarBankServidor servidor;
    private HttpClient http;
    private String base;
    private final Gson gson = new Gson();

    @BeforeEach
    void setUp() throws Exception {
        config = new ConfiguracionMemoria();
        config.obtenerClientes().registrar("C001", "Ana Cliente", "ana@starbank.test", "3000000001", "ClienteUno-21".toCharArray());
        config.obtenerClientes().registrar("C002", "Luis Cliente", "luis@starbank.test", "3000000002", "ClienteDos-21".toCharArray());
        config.crearAdministrador("A001", "Admin Test", "admin@starbank.test", "3000000099", "AdminStar-21".toCharArray());
        servidor = new StarBankServidor(config, 0);
        servidor.iniciar();
        base = "http://127.0.0.1:" + servidor.obtenerPuerto();
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterEach
    void tearDown() { if (servidor != null) servidor.detener(); }

    @Test
    void resumenYListadosAdmin() throws Exception {
        String admin = tokenLogin("admin@starbank.test", "AdminStar-21");
        String ana = tokenLogin("ana@starbank.test", "ClienteUno-21");
        // crear datos
        JsonObject c1 = gson.fromJson(post("/api/cuentas", ana, "{\"tipo\":\"AHORROS\"}").body(), JsonObject.class);
        String n1 = c1.get("numero").getAsString();
        post("/api/transacciones/depositos", ana, "{\"numeroCuenta\":\""+n1+"\",\"monto\":\"50000.00\",\"descripcion\":\"Dep\"}");

        HttpResponse<String> resumen = get("/api/admin/resumen", admin);
        assertEquals(200, resumen.statusCode(), resumen.body());
        JsonObject r = gson.fromJson(resumen.body(), JsonObject.class);
        assertTrue(r.get("totalClientes").getAsInt() >= 2);
        assertTrue(r.get("totalCuentas").getAsInt() >= 1);
        assertTrue(r.get("totalTransacciones").getAsInt() >= 1);
        assertTrue(r.get("actividadReciente").getAsJsonArray().size() >= 0);

        assertEquals(200, get("/api/admin/clientes", admin).statusCode());
        assertEquals(200, get("/api/admin/cuentas", admin).statusCode());
        assertEquals(200, get("/api/admin/transacciones", admin).statusCode());
        assertEquals(200, get("/api/admin/auditoria", admin).statusCode());
    }

    @Test
    void gestionClientesYCuentasAdmin() throws Exception {
        String admin = tokenLogin("admin@starbank.test", "AdminStar-21");
        HttpResponse<String> detalle = get("/api/admin/clientes/C001", admin);
        assertEquals(200, detalle.statusCode(), detalle.body());
        JsonObject cli = gson.fromJson(detalle.body(), JsonObject.class);
        assertEquals("Ana Cliente", cli.get("nombre").getAsString());

        HttpResponse<String> upd = put("/api/admin/clientes/C001", admin, "{\"nombre\":\"Ana Editada\",\"correo\":\"ana@starbank.test\",\"telefono\":\"3000000001\"}");
        assertEquals(200, upd.statusCode(), upd.body());
        assertEquals("Ana Editada", gson.fromJson(get("/api/admin/clientes/C001", admin).body(), JsonObject.class).get("nombre").getAsString());

        HttpResponse<String> estado = post("/api/admin/clientes/C001/estado", admin, "{\"estado\":\"BLOQUEADO\"}");
        assertEquals(200, estado.statusCode(), estado.body());
        assertEquals("BLOQUEADO", gson.fromJson(get("/api/admin/clientes/C001", admin).body(), JsonObject.class).get("estado").getAsString());
        post("/api/admin/clientes/C001/estado", admin, "{\"estado\":\"ACTIVO\"}");

        HttpResponse<String> crear = post("/api/admin/cuentas", admin, "{\"identificacionCliente\":\"C001\",\"tipo\":\"AHORROS\"}");
        assertEquals(201, crear.statusCode(), crear.body());
        String num = gson.fromJson(crear.body(), JsonObject.class).get("numero").getAsString();
        assertEquals(200, get("/api/admin/clientes/C001/cuentas", admin).statusCode());
        assertEquals(200, get("/api/admin/cuentas/" + num, admin).statusCode());
        assertEquals(200, post("/api/admin/cuentas/" + num + "/bloquear", admin, null).statusCode());
        assertEquals("BLOQUEADA", gson.fromJson(get("/api/admin/cuentas/" + num, admin).body(), JsonObject.class).get("estado").getAsString());
        assertEquals(200, post("/api/admin/cuentas/" + num + "/desbloquear", admin, null).statusCode());
    }

    @Test
    void clienteNormalNoAccedeAAdmin() throws Exception {
        String ana = tokenLogin("ana@starbank.test", "ClienteUno-21");
        String[] rutas = {"/api/admin/resumen","/api/admin/clientes","/api/admin/cuentas","/api/admin/transacciones","/api/admin/auditoria"};
        for (String r : rutas) {
            HttpResponse<String> resp = get(r, ana);
            assertEquals(403, resp.statusCode(), "Ruta " + r + " debe rechazar cliente: " + resp.body());
        }
        assertEquals(403, post("/api/admin/cuentas", ana, "{\"identificacionCliente\":\"C001\",\"tipo\":\"AHORROS\"}").statusCode());
        assertEquals(403, post("/api/admin/clientes/C001/estado", ana, "{\"estado\":\"BLOQUEADO\"}").statusCode());
    }

    @Test
    void sesionExpiradaEsRechazada() throws Exception {
        String ana = tokenLogin("ana@starbank.test", "ClienteUno-21");
        Sesion s = config.obtenerRepositorioSesiones().buscarPorIdentificador(ana).orElseThrow();
        Sesion expirada = new Sesion(s.obtenerIdentificador(), s.obtenerIdentificacionUsuario(), s.obtenerFechaCreacion(), s.obtenerUltimaActividad(), LocalDateTime.now().minusMinutes(1), true);
        config.obtenerRepositorioSesiones().actualizar(expirada);
        HttpResponse<String> resp = get("/api/cuentas", ana);
        assertEquals(401, resp.statusCode());
        JsonObject err = gson.fromJson(resp.body(), JsonObject.class);
        assertEquals("SESION_EXPIRADA", err.get("codigo").getAsString());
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
    private HttpResponse<String> put(String path, String token, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder().uri(URI.create(base + path)).header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) b.header("Authorization", "Bearer " + token);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
    private String tokenLogin(String correo, String clave) throws Exception {
        HttpResponse<String> resp = post("/api/auth/login", null, "{\"correo\":\""+correo+"\",\"clave\":\""+clave+"\"}");
        assertEquals(200, resp.statusCode(), resp.body());
        return gson.fromJson(resp.body(), JsonObject.class).get("tokenSesion").getAsString();
    }
}
