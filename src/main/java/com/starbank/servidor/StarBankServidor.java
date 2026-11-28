package com.starbank.servidor;

import com.starbank.api.dto.*;
import com.starbank.api.json.JsonUtil;
import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.excepciones.*;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Usuario;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

public class StarBankServidor {
    private final ConfiguracionServicios config;
    private final HttpServer server;
    private final boolean https;

    public StarBankServidor(ConfiguracionServicios config, int puerto) throws IOException {
        this(config, puerto, null);
    }

    public StarBankServidor(ConfiguracionServicios config, int puerto, SSLContext sslContext) throws IOException {
        this.config = config;
        if (sslContext != null) {
            HttpsServer httpsServer = HttpsServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
            httpsServer.setHttpsConfigurator(new HttpsConfigurator(sslContext));
            this.server = httpsServer;
            this.https = true;
        } else {
            this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
            this.https = false;
        }
        this.server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/api/salud", this::salud);
        server.createContext("/api/auth/login", this::login);
        server.createContext("/api/auth/yo", this::yo);
        server.createContext("/api/auth/logout", this::logout);
    }

    public void iniciar() { server.start(); }
    public void detener() { server.stop(0); }
    public int obtenerPuerto() { return server.getAddress().getPort(); }
    public boolean esHttps() { return https; }

    private void salud(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) { enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return; }
        EstadoServidorRespuesta r = new EstadoServidorRespuesta();
        r.estado = "ok"; r.servicio = "StarBank"; r.version = "1.0";
        enviarJson(ex, 200, r);
    }

    private void login(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) { enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return; }
        try {
            LoginSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), LoginSolicitud.class);
            char[] clave = req.clave == null ? null : req.clave.toCharArray();
            Sesion sesion = config.obtenerAutenticacion().iniciarSesion(req.correo, clave);
            Usuario usuario = config.obtenerAutorizacion().exigirUsuario(sesion.obtenerIdentificador());
            enviarJson(ex, 200, aSesionRespuesta(sesion, usuario));
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void yo(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) { enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return; }
        try {
            String token = token(ex);
            Usuario usuario = config.obtenerAutorizacion().exigirUsuario(token);
            Sesion sesion = config.obtenerSesiones().validar(token);
            enviarJson(ex, 200, aSesionRespuesta(sesion, usuario));
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void logout(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) { enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return; }
        try {
            String token = token(ex);
            config.obtenerAutenticacion().cerrarSesion(token);
            enviarJson(ex, 200, java.util.Map.of("mensaje", "Sesión cerrada."));
        } catch (Exception e) { manejarError(ex, e); }
    }

    private String token(HttpExchange ex) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) return auth.substring(7).trim();
        throw new SesionInvalidaException("Sesión inválida o ausente.");
    }

    private SesionRespuesta aSesionRespuesta(Sesion sesion, Usuario usuario) {
        SesionRespuesta r = new SesionRespuesta();
        r.tokenSesion = sesion.obtenerIdentificador();
        r.expiraEn = sesion.obtenerFechaExpiracion().toString();
        UsuarioRespuesta u = new UsuarioRespuesta();
        u.identificacion = usuario.obtenerIdentificacion();
        u.nombre = usuario.obtenerNombre();
        u.correo = usuario.obtenerCorreo();
        u.telefono = usuario.obtenerTelefono();
        u.rol = usuario.obtenerRol().name();
        u.estado = usuario.obtenerEstado().name();
        r.usuario = u;
        return r;
    }

    private void manejarError(HttpExchange ex, Exception e) throws IOException {
        if (e instanceof AutenticacionException) { enviarError(ex, 401, "AUTENTICACION", e.getMessage()); return; }
        if (e instanceof SesionExpiradaException) { enviarError(ex, 401, "SESION_EXPIRADA", e.getMessage()); return; }
        if (e instanceof SesionInvalidaException) { enviarError(ex, 401, "SESION_INVALIDA", e.getMessage()); return; }
        if (e instanceof AccesoDenegadoException) { enviarError(ex, 403, "ACCESO_DENEGADO", e.getMessage()); return; }
        if (e instanceof ValidacionException) { enviarError(ex, 400, "VALIDACION", e.getMessage()); return; }
        if (e instanceof RegistroNoEncontradoException) { enviarError(ex, 404, "NO_ENCONTRADO", e.getMessage()); return; }
        enviarError(ex, 500, "ERROR_INTERNO", "Error interno del servidor.");
    }

    private void enviarJson(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = JsonUtil.aJson(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        ex.close();
    }

    private void enviarError(HttpExchange ex, int status, String codigo, String mensaje) throws IOException {
        enviarJson(ex, status, new ErrorRespuesta(codigo, mensaje));
    }
}
