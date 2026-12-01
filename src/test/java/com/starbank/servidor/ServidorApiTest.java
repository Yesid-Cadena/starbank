package com.starbank.servidor;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.starbank.configuracion.ConfiguracionMemoria;
import com.starbank.modelo.entidades.Sesion;
import org.junit.jupiter.api.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class ServidorApiTest {
    private ConfiguracionMemoria config;
    private StarBankServidor servidor;
    private HttpClient http;
    private String base;
    private final Gson gson = new Gson();

    @BeforeEach
    void setUp() throws Exception {
        config = new ConfiguracionMemoria();
        config.obtenerClientes().registrar("C001", "Ana Cliente", "ana@starbank.test", "3000000001", "ClienteUno-21".toCharArray());
        config.crearAdministrador("A001", "Admin StarBank", "admin@starbank.test", "3000000099", "AdminStar-21".toCharArray());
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
    void servidorArrancaYRespondeSalud() throws Exception {
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/salud")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
        JsonObject json = gson.fromJson(resp.body(), JsonObject.class);
        assertEquals("ok", json.get("estado").getAsString());
    }

    @Test
    void loginValidoDevuelveSesionYUsuarioSinDatosSensibles() throws Exception {
        HttpResponse<String> resp = login("ana@starbank.test", "ClienteUno-21");
        assertEquals(200, resp.statusCode());
        String body = resp.body();
        assertFalse(body.contains("hash"), body);
        assertFalse(body.contains("sal"), body);
        assertFalse(body.contains("claveProtegida"), body);
        assertFalse(body.contains("ClaveProtegida"), body);
        assertFalse(body.contains("resumen"), body);
        assertFalse(body.toLowerCase().contains("password"), body);
        assertFalse(body.contains("AdminStar-21"), body);
        assertFalse(body.contains("ClienteUno-21"), body);
        JsonObject json = gson.fromJson(body, JsonObject.class);
        assertNotNull(json.get("tokenSesion").getAsString());
        assertEquals("CLIENTE", json.get("usuario").getAsJsonObject().get("rol").getAsString());
    }

    @Test
    void loginInvalidoRechaza() throws Exception {
        HttpResponse<String> resp = login("ana@starbank.test", "mala-21");
        assertEquals(401, resp.statusCode());
        JsonObject json = gson.fromJson(resp.body(), JsonObject.class);
        assertNotNull(json.get("codigo"));
    }

    @Test
    void consultaUsuarioAutenticado() throws Exception {
        String token = tokenLogin("ana@starbank.test", "ClienteUno-21");
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/auth/yo"))
                .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
        JsonObject json = gson.fromJson(resp.body(), JsonObject.class);
        assertEquals("ana@starbank.test", json.get("usuario").getAsJsonObject().get("correo").getAsString());
    }

    @Test
    void consultaSinAutorizacionRechaza() throws Exception {
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/auth/yo")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, resp.statusCode());
    }

    @Test
    void cierreSesionInvalidaToken() throws Exception {
        String token = tokenLogin("ana@starbank.test", "ClienteUno-21");
        HttpResponse<String> logout = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/auth/logout"))
                .header("Authorization", "Bearer " + token).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, logout.statusCode());
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/auth/yo"))
                .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, resp.statusCode());
    }

    @Test
    void sesionExpiradaRechaza() throws Exception {
        String token = tokenLogin("ana@starbank.test", "ClienteUno-21");
        Sesion s = config.obtenerRepositorioSesiones().buscarPorIdentificador(token).orElseThrow();
        Sesion expirada = new Sesion(s.obtenerIdentificador(), s.obtenerIdentificacionUsuario(), s.obtenerFechaCreacion().minusMinutes(60), s.obtenerUltimaActividad().minusMinutes(60), LocalDateTime.now().minusMinutes(1), true);
        config.obtenerRepositorioSesiones().actualizar(expirada);
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/auth/yo"))
                .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, resp.statusCode());
    }

    @Test
    void autenticacionesConcurrentes() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Callable<Integer>> tareas = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            tareas.add(() -> {
                String correo = idx % 2 == 0 ? "ana@starbank.test" : "admin@starbank.test";
                String clave = idx % 2 == 0 ? "ClienteUno-21" : "AdminStar-21";
                HttpResponse<String> resp = login(correo, clave);
                return resp.statusCode();
            });
        }
        List<Future<Integer>> resultados = pool.invokeAll(tareas);
        pool.shutdown();
        assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS));
        for (Future<Integer> f : resultados) assertEquals(200, f.get());
    }

    private HttpResponse<String> login(String correo, String clave) throws Exception {
        String body = "{\"correo\":\"" + correo + "\",\"clave\":\"" + clave + "\"}";
        return http.send(HttpRequest.newBuilder().uri(URI.create(base + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private String tokenLogin(String correo, String clave) throws Exception {
        HttpResponse<String> resp = login(correo, clave);
        assertEquals(200, resp.statusCode(), resp.body());
        return gson.fromJson(resp.body(), JsonObject.class).get("tokenSesion").getAsString();
    }
}
