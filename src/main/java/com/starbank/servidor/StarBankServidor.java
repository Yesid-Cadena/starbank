package com.starbank.servidor;

import com.starbank.api.dto.*;
import com.starbank.api.json.JsonUtil;
import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.excepciones.*;
import com.starbank.modelo.entidades.*;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import com.starbank.modelo.enumeraciones.TipoTransaccion;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executors;

public class StarBankServidor {
    private final ConfiguracionServicios config;
    private final HttpServer server;
    private final boolean https;

    public StarBankServidor(ConfiguracionServicios config, int puerto) throws IOException { this(config, puerto, null); }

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
        server.createContext("/api/auth/clave", this::cambiarClave);
        server.createContext("/api/clientes/registro", this::registro);
        server.createContext("/api/clientes/perfil", this::perfil);
        server.createContext("/api/cuentas", this::cuentas);
        server.createContext("/api/transacciones", this::transacciones);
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
            char[] clave = req == null || req.clave == null ? null : req.clave.toCharArray();
            Sesion sesion = config.obtenerAutenticacion().iniciarSesion(req == null ? null : req.correo, clave);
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
            config.obtenerAutenticacion().cerrarSesion(token(ex));
            enviarJson(ex, 200, Map.of("mensaje", "Sesión cerrada."));
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void cambiarClave(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) { enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return; }
        try {
            String token = token(ex);
            CambioClaveSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), CambioClaveSolicitud.class);
            char[] actual = req == null || req.claveActual == null ? null : req.claveActual.toCharArray();
            char[] nueva = req == null || req.claveNueva == null ? null : req.claveNueva.toCharArray();
            Sesion nuevaSesion = config.obtenerAutenticacion().cambiarClave(token, actual, nueva);
            Usuario usuario = config.obtenerAutorizacion().exigirUsuario(nuevaSesion.obtenerIdentificador());
            enviarJson(ex, 200, aSesionRespuesta(nuevaSesion, usuario));
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void registro(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) { enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return; }
        try {
            RegistroSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), RegistroSolicitud.class);
            if (req == null) throw new ValidacionException("Solicitud inválida.");
            char[] clave = req.clave == null ? null : req.clave.toCharArray();
            Cliente cliente = config.obtenerClientes().registrar(req.identificacion, req.nombre, req.correo, req.telefono, clave);
            enviarJson(ex, 201, aUsuarioRespuesta(cliente));
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void perfil(HttpExchange ex) throws IOException {
        try {
            String token = token(ex);
            Sesion sesion = config.obtenerSesiones().validar(token);
            if ("GET".equalsIgnoreCase(ex.getRequestMethod())) {
                Cliente cliente = config.obtenerClientes().consultarPerfil(sesion);
                enviarJson(ex, 200, aUsuarioRespuesta(cliente));
                return;
            }
            if ("PUT".equalsIgnoreCase(ex.getRequestMethod())) {
                PerfilActualizacionSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), PerfilActualizacionSolicitud.class);
                if (req == null) throw new ValidacionException("Solicitud inválida.");
                Cliente cliente = config.obtenerClientes().actualizarPerfil(sesion, req.nombre, req.correo, req.telefono);
                enviarJson(ex, 200, aUsuarioRespuesta(cliente));
                return;
            }
            enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido.");
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void cuentas(HttpExchange ex) throws IOException {
        try {
            String token = token(ex);
            Sesion sesion = config.obtenerSesiones().validar(token);
            String path = ex.getRequestURI().getPath();
            String resto = path.length() > "/api/cuentas".length() ? path.substring("/api/cuentas".length()) : "";
            if (resto.isEmpty() || "/".equals(resto)) {
                if ("GET".equalsIgnoreCase(ex.getRequestMethod())) {
                    List<CuentaRespuesta> resp = config.obtenerCuentas().consultarPorCliente(sesion).stream().map(this::aCuentaRespuesta).toList();
                    enviarJson(ex, 200, resp);
                    return;
                }
                if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                    CuentaCreacionSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), CuentaCreacionSolicitud.class);
                    if (req == null || req.tipo == null) throw new ValidacionException("El tipo de cuenta es obligatorio.");
                    TipoCuenta tipo = TipoCuenta.valueOf(req.tipo);
                    Cuenta cuenta = config.obtenerCuentas().abrirCuentaPropia(sesion, tipo);
                    enviarJson(ex, 201, aCuentaRespuesta(cuenta));
                    return;
                }
                enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido.");
                return;
            }
            String[] partes = resto.split("/");
            // /{numero}/saldo
            if (partes.length == 3 && "saldo".equals(partes[2]) && "GET".equalsIgnoreCase(ex.getRequestMethod())) {
                String numero = dec(partes[1]);
                BigDecimal saldo = config.obtenerCuentas().consultarSaldo(sesion, numero);
                enviarJson(ex, 200, Map.of("numeroCuenta", numero, "saldo", saldo.toPlainString()));
                return;
            }
            enviarError(ex, 404, "NO_ENCONTRADO", "Recurso no encontrado.");
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void transacciones(HttpExchange ex) throws IOException {
        try {
            String token = token(ex);
            Sesion sesion = config.obtenerSesiones().validar(token);
            String path = ex.getRequestURI().getPath();
            String metodo = ex.getRequestMethod();
            if (path.equals("/api/transacciones/depositos") && "POST".equalsIgnoreCase(metodo)) {
                OperacionMontoSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), OperacionMontoSolicitud.class);
                validarOp(req);
                Transaccion t = config.obtenerTransacciones().depositar(sesion, req.numeroCuenta, new BigDecimal(req.monto), req.descripcion);
                enviarJson(ex, 201, aTransaccionRespuesta(t));
                return;
            }
            if (path.equals("/api/transacciones/retiros") && "POST".equalsIgnoreCase(metodo)) {
                OperacionMontoSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), OperacionMontoSolicitud.class);
                validarOp(req);
                Transaccion t = config.obtenerTransacciones().retirar(sesion, req.numeroCuenta, new BigDecimal(req.monto), req.descripcion);
                enviarJson(ex, 201, aTransaccionRespuesta(t));
                return;
            }
            if (path.equals("/api/transacciones/transferencias") && "POST".equalsIgnoreCase(metodo)) {
                TransferenciaSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), TransferenciaSolicitud.class);
                if (req == null || req.cuentaOrigen == null || req.cuentaDestino == null || req.monto == null)
                    throw new ValidacionException("Solicitud de transferencia inválida.");
                Transaccion t = config.obtenerTransacciones().transferir(sesion, req.cuentaOrigen, req.cuentaDestino, new BigDecimal(req.monto), req.descripcion);
                enviarJson(ex, 201, aTransaccionRespuesta(t));
                return;
            }
            if (path.startsWith("/api/transacciones/cuenta/") && "GET".equalsIgnoreCase(metodo)) {
                String numero = dec(path.substring("/api/transacciones/cuenta/".length()));
                Map<String, String> q = query(ex.getRequestURI().getRawQuery());
                TipoTransaccion tipo = q.get("tipo") == null ? null : TipoTransaccion.valueOf(q.get("tipo"));
                LocalDateTime desde = q.get("desde") == null ? null : LocalDateTime.parse(q.get("desde"));
                LocalDateTime hasta = q.get("hasta") == null ? null : LocalDateTime.parse(q.get("hasta"));
                List<TransaccionRespuesta> resp = config.obtenerTransacciones().historialCuenta(sesion, numero, tipo, desde, hasta).stream().map(this::aTransaccionRespuesta).toList();
                enviarJson(ex, 200, resp);
                return;
            }
            if (path.equals("/api/transacciones/mias") && "GET".equalsIgnoreCase(metodo)) {
                Map<String, String> q = query(ex.getRequestURI().getRawQuery());
                TipoTransaccion tipo = q.get("tipo") == null ? null : TipoTransaccion.valueOf(q.get("tipo"));
                LocalDateTime desde = q.get("desde") == null ? null : LocalDateTime.parse(q.get("desde"));
                LocalDateTime hasta = q.get("hasta") == null ? null : LocalDateTime.parse(q.get("hasta"));
                List<TransaccionRespuesta> resp = config.obtenerTransacciones().historialCliente(sesion, tipo, desde, hasta).stream().map(this::aTransaccionRespuesta).toList();
                enviarJson(ex, 200, resp);
                return;
            }
            enviarError(ex, 404, "NO_ENCONTRADO", "Recurso no encontrado.");
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void validarOp(OperacionMontoSolicitud req) {
        if (req == null || req.numeroCuenta == null || req.monto == null) throw new ValidacionException("Solicitud inválida.");
    }

    private String token(HttpExchange ex) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) return auth.substring(7).trim();
        throw new SesionInvalidaException("Sesión inválida o ausente.");
    }

    private Map<String, String> query(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isBlank()) return map;
        for (String p : raw.split("&")) {
            int i = p.indexOf('=');
            if (i < 0) map.put(dec(p), "");
            else map.put(dec(p.substring(0, i)), dec(p.substring(i + 1)));
        }
        return map;
    }

    private String dec(String v) { return URLDecoder.decode(v, StandardCharsets.UTF_8); }

    private SesionRespuesta aSesionRespuesta(Sesion sesion, Usuario usuario) {
        SesionRespuesta r = new SesionRespuesta();
        r.tokenSesion = sesion.obtenerIdentificador();
        r.expiraEn = sesion.obtenerFechaExpiracion().toString();
        r.usuario = aUsuarioRespuesta(usuario);
        return r;
    }

    private UsuarioRespuesta aUsuarioRespuesta(Usuario usuario) {
        UsuarioRespuesta u = new UsuarioRespuesta();
        u.identificacion = usuario.obtenerIdentificacion();
        u.nombre = usuario.obtenerNombre();
        u.correo = usuario.obtenerCorreo();
        u.telefono = usuario.obtenerTelefono();
        u.rol = usuario.obtenerRol().name();
        u.estado = usuario.obtenerEstado().name();
        return u;
    }

    private CuentaRespuesta aCuentaRespuesta(Cuenta c) {
        CuentaRespuesta r = new CuentaRespuesta();
        r.numero = c.obtenerNumeroCuenta();
        r.tipo = c.obtenerTipoCuenta().name();
        r.estado = c.obtenerEstado().name();
        r.saldo = c.consultarSaldo().toPlainString();
        r.identificacionCliente = c.obtenerCliente().obtenerIdentificacion();
        r.nombreCliente = c.obtenerCliente().obtenerNombre();
        r.fechaCreacion = c.obtenerFechaCreacion().toString();
        return r;
    }

    private TransaccionRespuesta aTransaccionRespuesta(Transaccion t) {
        TransaccionRespuesta r = new TransaccionRespuesta();
        r.identificador = t.obtenerIdentificador();
        r.tipo = t.obtenerTipo().name();
        r.monto = t.obtenerMonto().toPlainString();
        r.fechaHora = t.obtenerFechaHora().toString();
        r.cuentaOrigen = t.obtenerCuentaOrigen();
        r.cuentaDestino = t.obtenerCuentaDestino();
        r.estado = t.obtenerEstado().name();
        r.descripcion = t.obtenerDescripcion();
        return r;
    }

    private void manejarError(HttpExchange ex, Exception e) throws IOException {
        if (e instanceof AutenticacionException) { enviarError(ex, 401, "AUTENTICACION", e.getMessage()); return; }
        if (e instanceof SesionExpiradaException) { enviarError(ex, 401, "SESION_EXPIRADA", e.getMessage()); return; }
        if (e instanceof SesionInvalidaException) { enviarError(ex, 401, "SESION_INVALIDA", e.getMessage()); return; }
        if (e instanceof AccesoDenegadoException) { enviarError(ex, 403, "ACCESO_DENEGADO", e.getMessage()); return; }
        if (e instanceof RegistroDuplicadoException) { enviarError(ex, 409, "CONFLICTO", e.getMessage()); return; }
        if (e instanceof RegistroNoEncontradoException) { enviarError(ex, 404, "NO_ENCONTRADO", e.getMessage()); return; }
        if (e instanceof OperacionRechazadaException) { enviarError(ex, 422, "OPERACION_RECHAZADA", e.getMessage()); return; }
        if (e instanceof ValidacionException) { enviarError(ex, 400, "VALIDACION", e.getMessage()); return; }
        if (e instanceof IllegalArgumentException) { enviarError(ex, 400, "VALIDACION", "Solicitud inválida."); return; }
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
