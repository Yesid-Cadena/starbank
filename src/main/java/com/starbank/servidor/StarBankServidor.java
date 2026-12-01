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
    private final String bind;

    public StarBankServidor(ConfiguracionServicios config, int puerto) throws IOException { this(config, puerto, null); }

    public StarBankServidor(ConfiguracionServicios config, int puerto, SSLContext sslContext) throws IOException { this(config, puerto, sslContext, "127.0.0.1"); }

    public StarBankServidor(ConfiguracionServicios config, int puerto, SSLContext sslContext, String bind) throws IOException {
        this.config = config;
        this.bind = (bind == null || bind.isBlank()) ? "127.0.0.1" : bind.trim();
        InetSocketAddress direccion = new InetSocketAddress(this.bind, puerto);
        if (sslContext != null) {
            HttpsServer httpsServer = HttpsServer.create(direccion, 0);
            httpsServer.setHttpsConfigurator(new HttpsConfigurator(sslContext));
            this.server = httpsServer;
            this.https = true;
        } else {
            this.server = HttpServer.create(direccion, 0);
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
        server.createContext("/api/solicitudes", ex -> solicitudes(ex, false));
        server.createContext("/api/admin", this::admin);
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

    private void admin(HttpExchange ex) throws IOException {
        try {
            String token = token(ex);
            Sesion sesion = config.obtenerSesiones().validar(token);
            // autorización se valida en servicios; adicionalmente forzamos rol admin temprano
            config.obtenerAutorizacion().exigirAdministrador(token);
            String path = ex.getRequestURI().getPath();
            String m = ex.getRequestMethod();
            if (path.startsWith("/api/admin/reportes/")) {
                if (!m.equals("GET")) { enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return; }
                var tipos = Map.of("clientes", com.starbank.modelo.enumeraciones.TipoReporte.CLIENTES,
                        "cuentas", com.starbank.modelo.enumeraciones.TipoReporte.CUENTAS,
                        "transacciones", com.starbank.modelo.enumeraciones.TipoReporte.TRANSACCIONES,
                        "actividad", com.starbank.modelo.enumeraciones.TipoReporte.ACTIVIDAD);
                var tipo = tipos.get(path.substring("/api/admin/reportes/".length()));
                if (tipo == null) { enviarError(ex, 404, "NO_ENCONTRADO", "Reporte no encontrado."); return; }
                var q = query(ex.getRequestURI().getRawQuery());
                if (!Set.of("desde", "hasta", "tipo", "estado").containsAll(q.keySet()))
                    throw new ValidacionException("Filtro de reporte desconocido.");
                var filtros = new ReporteFiltros(q.get("desde"), q.get("hasta"), q.get("tipo"), q.get("estado"));
                enviarJson(ex, 200, new com.starbank.controlador.gateway.GatewayReporteLocal(config).generar(token, tipo, filtros));
                return;
            }
            if (path.equals("/api/admin/solicitudes") || path.startsWith("/api/admin/solicitudes/")) {
                solicitudes(ex, true); return;
            }
            if (path.equals("/api/admin/resumen") && "GET".equalsIgnoreCase(m)) { adminResumen(ex, sesion); return; }
            if (path.equals("/api/admin/clientes") && "GET".equalsIgnoreCase(m)) { adminListarClientes(ex, sesion); return; }
            if (path.startsWith("/api/admin/clientes/")) { adminClientes(ex, sesion, path, m); return; }
            if (path.equals("/api/admin/cuentas") && "GET".equalsIgnoreCase(m)) { adminListarCuentas(ex, sesion); return; }
            if (path.equals("/api/admin/cuentas") && "POST".equalsIgnoreCase(m)) { adminCrearCuenta(ex, sesion); return; }
            if (path.startsWith("/api/admin/cuentas/")) { adminCuentas(ex, sesion, path, m); return; }
            if (path.equals("/api/admin/transacciones") && "GET".equalsIgnoreCase(m)) { adminTransacciones(ex, sesion); return; }
            if (path.equals("/api/admin/auditoria") && "GET".equalsIgnoreCase(m)) { adminAuditoria(ex, sesion); return; }
            enviarError(ex, 404, "NO_ENCONTRADO", "Recurso no encontrado.");
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void adminResumen(HttpExchange ex, Sesion sesion) throws IOException {
        var clientes = config.obtenerClientes().listarClientes(sesion);
        java.util.List<Cuenta> cuentas = new java.util.ArrayList<>();
        for (Cliente c : clientes) cuentas.addAll(config.obtenerCuentas().consultarPorCliente(sesion, c.obtenerIdentificacion()));
        var txs = config.obtenerTransacciones().listarTodas(sesion);
        var acts = config.obtenerAuditoria().listar(sesion, config.obtenerAutorizacion());
        ResumenAdminRespuesta r = new ResumenAdminRespuesta();
        r.totalClientes = clientes.size();
        r.clientesActivos = (int) clientes.stream().filter(c -> c.obtenerEstado() == com.starbank.modelo.enumeraciones.EstadoUsuario.ACTIVO).count();
        r.clientesInactivos = r.totalClientes - r.clientesActivos;
        r.totalCuentas = cuentas.size();
        r.cuentasActivas = (int) cuentas.stream().filter(c -> c.obtenerEstado() == com.starbank.modelo.enumeraciones.EstadoCuenta.ACTIVA).count();
        r.cuentasBloqueadas = r.totalCuentas - r.cuentasActivas;
        r.totalTransacciones = txs.size();
        int from = Math.max(0, acts.size() - 8);
        r.actividadReciente = new java.util.ArrayList<>();
        for (RegistroActividad a : acts.subList(from, acts.size())) r.actividadReciente.add(aActividadRespuesta(a));
        enviarJson(ex, 200, r);
    }

    private void solicitudes(HttpExchange ex, boolean admin) throws IOException {
        try {
            String token = token(ex);
            if (admin) config.obtenerAutorizacion().exigirAdministrador(token);
            else config.obtenerAutorizacion().exigirCliente(token);
            String raiz = admin ? "/api/admin/solicitudes" : "/api/solicitudes";
            String path = ex.getRequestURI().getPath();
            String metodo = ex.getRequestMethod();
            var gateway = new com.starbank.controlador.gateway.GatewaySolicitudLocal(config);
            if (path.equals(raiz)) {
                if (admin && metodo.equals("GET")) { enviarJson(ex, 200, gateway.listar(token)); return; }
                if (!admin && metodo.equals("POST")) {
                    var req = JsonUtil.desdeJson(ex.getRequestBody(), SolicitudCreacion.class);
                    if (req == null) throw new ValidacionException("Complete el tipo y la descripción.");
                    enviarJson(ex, 201, gateway.crear(token, req.tipo(), req.descripcion())); return;
                }
                enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return;
            }
            if (!path.startsWith(raiz + "/")) { enviarError(ex, 404, "NO_ENCONTRADO", "Recurso no encontrado."); return; }
            String[] partes = path.substring(raiz.length() + 1).split("/", -1);
            if (!admin && partes.length == 1 && partes[0].equals("mias") && metodo.equals("GET")) {
                enviarJson(ex, 200, gateway.propias(token)); return;
            }
            if (partes.length == 1 && !partes[0].isBlank()) {
                if (!metodo.equals("GET")) { enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return; }
                enviarJson(ex, 200, admin ? gateway.consultar(token, partes[0]) : gateway.propia(token, partes[0])); return;
            }
            if (admin && partes.length == 2 && (partes[1].equals("respuesta") || partes[1].equals("estado"))) {
                if (!(partes[1].equals("respuesta") ? metodo.equals("POST") : metodo.equals("PUT"))) {
                    enviarError(ex, 405, "METODO_NO_PERMITIDO", "Método no permitido."); return;
                }
                var req = JsonUtil.desdeJson(ex.getRequestBody(), SolicitudAtencion.class);
                if (req == null || req.version() == null || req.version() < 0)
                    throw new ValidacionException("La versión de la solicitud es obligatoria.");
                if (partes[1].equals("respuesta")) {
                    enviarJson(ex, 200, gateway.responder(token, partes[0], req.respuesta(), req.version()));
                } else {
                    if (req.estado() == null) throw new ValidacionException("El estado es obligatorio.");
                    enviarJson(ex, 200, gateway.cambiarEstado(token, partes[0],
                            com.starbank.modelo.enumeraciones.EstadoSolicitud.valueOf(req.estado()), req.version()));
                }
                return;
            }
            enviarError(ex, 404, "NO_ENCONTRADO", "Recurso no encontrado.");
        } catch (Exception e) { manejarError(ex, e); }
    }

    private void adminListarClientes(HttpExchange ex, Sesion sesion) throws IOException {
        enviarJson(ex, 200, config.obtenerClientes().listarClientes(sesion).stream().map(this::aUsuarioRespuesta).toList());
    }

    private void adminClientes(HttpExchange ex, Sesion sesion, String path, String m) throws IOException {
        String resto = path.substring("/api/admin/clientes/".length());
        String[] partes = resto.split("/");
        String id = dec(partes[0]);
        if (partes.length == 1 && "GET".equalsIgnoreCase(m)) {
            enviarJson(ex, 200, aUsuarioRespuesta(config.obtenerClientes().consultar(sesion, id)));
            return;
        }
        if (partes.length == 1 && "PUT".equalsIgnoreCase(m)) {
            PerfilActualizacionSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), PerfilActualizacionSolicitud.class);
            if (req == null) throw new ValidacionException("Solicitud inválida.");
            Cliente actualizado = config.obtenerClientes().actualizarInformacion(sesion, id, req.nombre, req.correo, req.telefono);
            enviarJson(ex, 200, aUsuarioRespuesta(actualizado));
            return;
        }
        if (partes.length == 2 && "cuentas".equals(partes[1]) && "GET".equalsIgnoreCase(m)) {
            enviarJson(ex, 200, config.obtenerCuentas().consultarPorCliente(sesion, id).stream().map(this::aCuentaRespuesta).toList());
            return;
        }
        if (partes.length == 2 && "estado".equals(partes[1]) && ("PUT".equalsIgnoreCase(m) || "POST".equalsIgnoreCase(m))) {
            CambioEstadoSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), CambioEstadoSolicitud.class);
            if (req == null || req.estado == null) throw new ValidacionException("Estado inválido.");
            config.obtenerClientes().cambiarEstado(sesion, id, com.starbank.modelo.enumeraciones.EstadoUsuario.valueOf(req.estado));
            enviarJson(ex, 200, Map.of("mensaje", "Estado actualizado."));
            return;
        }
        enviarError(ex, 404, "NO_ENCONTRADO", "Recurso no encontrado.");
    }

    private void adminListarCuentas(HttpExchange ex, Sesion sesion) throws IOException {
        java.util.List<Cuenta> todas = new java.util.ArrayList<>();
        for (Cliente c : config.obtenerClientes().listarClientes(sesion)) todas.addAll(config.obtenerCuentas().consultarPorCliente(sesion, c.obtenerIdentificacion()));
        enviarJson(ex, 200, todas.stream().map(this::aCuentaRespuesta).toList());
    }

    private void adminCrearCuenta(HttpExchange ex, Sesion sesion) throws IOException {
        AdminCuentaCreacionSolicitud req = JsonUtil.desdeJson(ex.getRequestBody(), AdminCuentaCreacionSolicitud.class);
        if (req == null || req.identificacionCliente == null || req.tipo == null) throw new ValidacionException("Solicitud inválida.");
        Cuenta cuenta = config.obtenerCuentas().crear(sesion, req.identificacionCliente, TipoCuenta.valueOf(req.tipo));
        enviarJson(ex, 201, aCuentaRespuesta(cuenta));
    }

    private void adminCuentas(HttpExchange ex, Sesion sesion, String path, String m) throws IOException {
        String resto = path.substring("/api/admin/cuentas/".length());
        String[] partes = resto.split("/");
        String numero = dec(partes[0]);
        if (partes.length == 1 && "GET".equalsIgnoreCase(m)) {
            enviarJson(ex, 200, aCuentaRespuesta(config.obtenerCuentas().consultar(sesion, numero)));
            return;
        }
        if (partes.length == 2 && "bloquear".equals(partes[1]) && "POST".equalsIgnoreCase(m)) {
            config.obtenerCuentas().bloquear(sesion, numero);
            enviarJson(ex, 200, Map.of("mensaje", "Cuenta bloqueada."));
            return;
        }
        if (partes.length == 2 && "desbloquear".equals(partes[1]) && "POST".equalsIgnoreCase(m)) {
            config.obtenerCuentas().desbloquear(sesion, numero);
            enviarJson(ex, 200, Map.of("mensaje", "Cuenta desbloqueada."));
            return;
        }
        enviarError(ex, 404, "NO_ENCONTRADO", "Recurso no encontrado.");
    }

    private void adminTransacciones(HttpExchange ex, Sesion sesion) throws IOException {
        enviarJson(ex, 200, config.obtenerTransacciones().listarTodas(sesion).stream().map(this::aTransaccionRespuesta).toList());
    }

    private void adminAuditoria(HttpExchange ex, Sesion sesion) throws IOException {
        enviarJson(ex, 200, config.obtenerAuditoria().listar(sesion, config.obtenerAutorizacion()).stream().map(this::aActividadRespuesta).toList());
    }

    private RegistroActividadRespuesta aActividadRespuesta(RegistroActividad a) {
        RegistroActividadRespuesta r = new RegistroActividadRespuesta();
        r.identificador = a.obtenerIdentificador();
        r.identificacionUsuario = a.obtenerIdentificacionUsuario();
        r.tipoActividad = a.obtenerTipoActividad();
        r.fechaHora = a.obtenerFechaHora() == null ? null : a.obtenerFechaHora().toString();
        r.resultado = a.obtenerResultado();
        r.descripcion = a.obtenerDescripcion();
        r.recursoAfectado = a.obtenerRecursoAfectado();
        return r;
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
        if (e instanceof SesionExpiradaException) { enviarError(ex, 401, "SESION_EXPIRADA", e.getMessage()); return; }
        if (e instanceof SesionInvalidaException) { enviarError(ex, 401, "SESION_INVALIDA", e.getMessage()); return; }
        if (e instanceof AutenticacionException) { enviarError(ex, 401, "AUTENTICACION", e.getMessage()); return; }
        if (e instanceof AccesoDenegadoException) { enviarError(ex, 403, "ACCESO_DENEGADO", e.getMessage()); return; }
        if (e instanceof RegistroDuplicadoException) { enviarError(ex, 409, "CONFLICTO", e.getMessage()); return; }
        if (e instanceof RegistroNoEncontradoException) { enviarError(ex, 404, "NO_ENCONTRADO", e.getMessage()); return; }
        if (e instanceof OperacionRechazadaException) { enviarError(ex, 422, "OPERACION_RECHAZADA", e.getMessage()); return; }
        if (e instanceof ValidacionException) { enviarError(ex, 400, "VALIDACION", e.getMessage()); return; }
        if (e instanceof IllegalArgumentException) { enviarError(ex, 400, "VALIDACION", "Solicitud inválida."); return; }
        if (e instanceof com.google.gson.JsonParseException || e instanceof java.time.format.DateTimeParseException) {
            enviarError(ex, 400, "VALIDACION", "Formato de solicitud inválido."); return;
        }
        enviarError(ex, 500, "ERROR_INTERNO", "Error interno del servidor.");
    }

    private void enviarJson(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = JsonUtil.aJson(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        ex.close();
    }

    private void enviarError(HttpExchange ex, int status, String codigo, String mensaje) throws IOException {
        enviarJson(ex, status, new ErrorRespuesta(codigo, mensaje));
    }
}
