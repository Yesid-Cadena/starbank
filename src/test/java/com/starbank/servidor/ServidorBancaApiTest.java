package com.starbank.servidor;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import com.starbank.configuracion.ConfiguracionMemoria;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class ServidorBancaApiTest {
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
        config.crearAdministrador("A001", "Admin StarBank", "admin@starbank.test", "3000000099", "AdminStar-21".toCharArray());
        servidor = new StarBankServidor(config, 0);
        servidor.iniciar();
        base = "http://127.0.0.1:" + servidor.obtenerPuerto();
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterEach
    void tearDown() { if (servidor != null) servidor.detener(); }

    @Test
    void registroPerfilYCambioClave() throws Exception {
        String reg = "{\"identificacion\":\"C003\",\"nombre\":\"Nuevo\",\"correo\":\"nuevo@starbank.test\",\"telefono\":\"3000000003\",\"clave\":\"Nuevo1234\"}";
        HttpResponse<String> r = post("/api/clientes/registro", null, reg);
        assertEquals(201, r.statusCode());
        String token = tokenLogin("nuevo@starbank.test", "Nuevo1234");

        HttpResponse<String> perfil = get("/api/clientes/perfil", token);
        assertEquals(200, perfil.statusCode());
        JsonObject p = gson.fromJson(perfil.body(), JsonObject.class);
        assertEquals("C003", p.get("identificacion").getAsString());
        assertFalse(perfil.body().contains("claveProtegida"));

        HttpResponse<String> upd = put("/api/clientes/perfil", token, "{\"nombre\":\"Nuevo Nombre\",\"correo\":\"nuevo@starbank.test\",\"telefono\":\"3001111111\"}");
        assertEquals(200, upd.statusCode());
        assertEquals("Nuevo Nombre", gson.fromJson(upd.body(), JsonObject.class).get("nombre").getAsString());

        HttpResponse<String> clave = post("/api/auth/clave", token, "{\"claveActual\":\"Nuevo1234\",\"claveNueva\":\"Nueva1234\"}");
        assertEquals(200, clave.statusCode());
        String nuevoToken = gson.fromJson(clave.body(), JsonObject.class).get("tokenSesion").getAsString();
        assertNotEquals(token, nuevoToken);
        assertEquals(401, get("/api/clientes/perfil", token).statusCode());
        assertEquals(200, get("/api/clientes/perfil", nuevoToken).statusCode());
    }

    @Test
    void cuentasDepositoRetiroTransferenciaHistorial() throws Exception {
        String ana = tokenLogin("ana@starbank.test", "ClienteUno-21");
        String luis = tokenLogin("luis@starbank.test", "ClienteDos-21");

        JsonObject cAna = gson.fromJson(post("/api/cuentas", ana, "{\"tipo\":\"AHORROS\"}").body(), JsonObject.class);
        JsonObject cLuis = gson.fromJson(post("/api/cuentas", luis, "{\"tipo\":\"AHORROS\"}").body(), JsonObject.class);
        String nAna = cAna.get("numero").getAsString();
        String nLuis = cLuis.get("numero").getAsString();
        assertEquals(201, post("/api/cuentas", ana, "{\"tipo\":\"AHORROS\"}").statusCode());

        assertEquals(201, post("/api/transacciones/depositos", ana, "{\"numeroCuenta\":\""+nAna+"\",\"monto\":\"100000.00\",\"descripcion\":\"Dep\"}").statusCode());
        assertEquals(201, post("/api/transacciones/retiros", ana, "{\"numeroCuenta\":\""+nAna+"\",\"monto\":\"10000.00\",\"descripcion\":\"Ret\"}").statusCode());
        HttpResponse<String> tr = post("/api/transacciones/transferencias", ana, "{\"cuentaOrigen\":\""+nAna+"\",\"cuentaDestino\":\""+nLuis+"\",\"monto\":\"20000.00\",\"descripcion\":\"Transf\"}");
        assertEquals(201, tr.statusCode());
        JsonObject tj = gson.fromJson(tr.body(), JsonObject.class);
        assertFalse(tr.body().contains("claveProtegida"));

        HttpResponse<String> saldo = get("/api/cuentas/" + nAna + "/saldo", ana);
        assertEquals(200, saldo.statusCode());
        assertEquals(new BigDecimal("70000.00"), new BigDecimal(gson.fromJson(saldo.body(), JsonObject.class).get("saldo").getAsString()));

        HttpResponse<String> hist = get("/api/transacciones/cuenta/" + nAna, ana);
        assertEquals(200, hist.statusCode());
        JsonArray arr = gson.fromJson(hist.body(), JsonArray.class);
        assertTrue(arr.size() >= 3);

        HttpResponse<String> mias = get("/api/transacciones/mias", ana);
        assertEquals(200, mias.statusCode());
        assertTrue(gson.fromJson(mias.body(), JsonArray.class).size() >= 3);
    }

    @Test
    void autorizacionPorPropiedad() throws Exception {
        String ana = tokenLogin("ana@starbank.test", "ClienteUno-21");
        String luis = tokenLogin("luis@starbank.test", "ClienteDos-21");
        String nAna = gson.fromJson(post("/api/cuentas", ana, "{\"tipo\":\"AHORROS\"}").body(), JsonObject.class).get("numero").getAsString();
        post("/api/transacciones/depositos", ana, "{\"numeroCuenta\":\""+nAna+"\",\"monto\":\"50000.00\",\"descripcion\":\"Dep\"}");

        assertEquals(403, get("/api/cuentas/" + nAna + "/saldo", luis).statusCode());
        var rr=post("/api/transacciones/retiros", luis, "{\"numeroCuenta\":\""+nAna+"\",\"monto\":\"1000.00\",\"descripcion\":\"x\"}");
        assertTrue(rr.statusCode() == 403, "status="+rr.statusCode()+" body="+rr.body());
        assertEquals(403, get("/api/transacciones/cuenta/" + nAna, luis).statusCode());
    }

    @Test
    void rechazosYNoExponeDatosSensibles() throws Exception {
        String ana = tokenLogin("ana@starbank.test", "ClienteUno-21");
        HttpResponse<String> sinAuth = get("/api/cuentas", null);
        assertEquals(401, sinAuth.statusCode());
        HttpResponse<String> invalido = post("/api/clientes/registro", null, "{\"identificacion\":\"\",\"nombre\":\"\",\"correo\":\"mal\",\"telefono\":\"\",\"clave\":\"1\"}");
        assertTrue(invalido.statusCode() >= 400);
        assertFalse(invalido.body().contains("claveProtegida"));
        assertFalse(invalido.body().contains("password"));
    }

    @Test
    void concurrenciaDepositosAtomicos() throws Exception {
        String ana = tokenLogin("ana@starbank.test", "ClienteUno-21");
        String nAna = gson.fromJson(post("/api/cuentas", ana, "{\"tipo\":\"AHORROS\"}").body(), JsonObject.class).get("numero").getAsString();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Callable<Integer>> tareas = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tareas.add(() -> post("/api/transacciones/depositos", ana, "{\"numeroCuenta\":\""+nAna+"\",\"monto\":\"1000.00\",\"descripcion\":\"c\"}").statusCode());
        }
        for (Future<Integer> f : pool.invokeAll(tareas)) assertEquals(201, f.get(20, TimeUnit.SECONDS));
        pool.shutdown();
        HttpResponse<String> saldo = get("/api/cuentas/" + nAna + "/saldo", ana);
        assertEquals(new BigDecimal("8000.00"), new BigDecimal(gson.fromJson(saldo.body(), JsonObject.class).get("saldo").getAsString()));
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder().uri(URI.create(base + path)).GET();
        if (token != null) b.header("Authorization", "Bearer " + token);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> post(String path, String token, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder().uri(URI.create(base + path)).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json));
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
