package com.starbank.cliente.remoto;

import com.starbank.api.dto.*;
import com.starbank.api.json.JsonUtil;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.modelo.entidades.*;
import com.starbank.modelo.enumeraciones.EstadoUsuario;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import java.net.http.HttpClient;
import java.time.LocalDateTime;
import java.util.*;

public class GatewayAdminRemoto implements GatewayAdmin {
    private final RemotoHttp http;
    public GatewayAdminRemoto(String baseUrl) { this(baseUrl, HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build()); }
    public GatewayAdminRemoto(String baseUrl, HttpClient client) { this.http = new RemotoHttp(baseUrl, client); }
    private String t(Sesion s) { return s == null ? null : s.obtenerIdentificador(); }

    @Override public ResumenAdminRespuesta resumen(Sesion sesion) {
        String body = http.get("/api/admin/resumen", t(sesion));
        ResumenAdminRespuesta r = JsonUtil.desdeJson(body, ResumenAdminRespuesta.class);
        if (r == null) r = new ResumenAdminRespuesta();
        if (r.actividadReciente == null) r.actividadReciente = new ArrayList<>();
        return r;
    }
    @Override public List<Cliente> listarClientes(Sesion sesion) {
        String body = http.get("/api/admin/clientes", t(sesion));
        List<UsuarioRespuesta> list = JsonUtil.desdeJsonLista(body, UsuarioRespuesta.class);
        return list.stream().map(RemotoMapper::aCliente).toList();
    }
    @Override public Cliente consultarCliente(Sesion sesion, String identificacion) {
        String body = http.get("/api/admin/clientes/" + java.net.URLEncoder.encode(identificacion, java.nio.charset.StandardCharsets.UTF_8), t(sesion));
        return RemotoMapper.aCliente(JsonUtil.desdeJson(body, UsuarioRespuesta.class));
    }
    @Override public void actualizarCliente(Sesion sesion, String identificacion, String nombre, String correo, String telefono) {
        PerfilActualizacionSolicitud req = new PerfilActualizacionSolicitud();
        req.nombre = nombre; req.correo = correo; req.telefono = telefono;
        http.put("/api/admin/clientes/" + java.net.URLEncoder.encode(identificacion, java.nio.charset.StandardCharsets.UTF_8), t(sesion), req);
    }
    @Override public void cambiarEstadoCliente(Sesion sesion, String identificacion, EstadoUsuario estado) {
        CambioEstadoSolicitud req = new CambioEstadoSolicitud(); req.estado = estado.name();
        http.post("/api/admin/clientes/" + java.net.URLEncoder.encode(identificacion, java.nio.charset.StandardCharsets.UTF_8) + "/estado", t(sesion), req);
    }
    @Override public List<Cuenta> cuentasDeCliente(Sesion sesion, String identificacion) {
        String body = http.get("/api/admin/clientes/" + java.net.URLEncoder.encode(identificacion, java.nio.charset.StandardCharsets.UTF_8) + "/cuentas", t(sesion));
        return RemotoMapper.aCuentas(JsonUtil.desdeJsonLista(body, CuentaRespuesta.class));
    }
    @Override public List<Cuenta> listarCuentas(Sesion sesion) {
        String body = http.get("/api/admin/cuentas", t(sesion));
        return RemotoMapper.aCuentas(JsonUtil.desdeJsonLista(body, CuentaRespuesta.class));
    }
    @Override public Cuenta crearCuenta(Sesion sesion, String identificacionCliente, TipoCuenta tipo) {
        AdminCuentaCreacionSolicitud req = new AdminCuentaCreacionSolicitud(); req.identificacionCliente = identificacionCliente; req.tipo = tipo.name();
        String body = http.post("/api/admin/cuentas", t(sesion), req);
        return RemotoMapper.aCuenta(JsonUtil.desdeJson(body, CuentaRespuesta.class));
    }
    @Override public void bloquearCuenta(Sesion sesion, String numero) {
        http.post("/api/admin/cuentas/" + java.net.URLEncoder.encode(numero, java.nio.charset.StandardCharsets.UTF_8) + "/bloquear", t(sesion), null);
    }
    @Override public void desbloquearCuenta(Sesion sesion, String numero) {
        http.post("/api/admin/cuentas/" + java.net.URLEncoder.encode(numero, java.nio.charset.StandardCharsets.UTF_8) + "/desbloquear", t(sesion), null);
    }
    @Override public List<Transaccion> listarTransacciones(Sesion sesion) {
        String body = http.get("/api/admin/transacciones", t(sesion));
        return RemotoMapper.aTransacciones(JsonUtil.desdeJsonLista(body, TransaccionRespuesta.class));
    }
    @Override public List<RegistroActividad> listarAuditoria(Sesion sesion) {
        String body = http.get("/api/admin/auditoria", t(sesion));
        List<RegistroActividadRespuesta> list = JsonUtil.desdeJsonLista(body, RegistroActividadRespuesta.class);
        List<RegistroActividad> out = new ArrayList<>();
        for (RegistroActividadRespuesta ra : list) out.add(new RegistroActividad(
            ra.identificador, ra.identificacionUsuario, ra.tipoActividad,
            ra.fechaHora == null ? LocalDateTime.now() : LocalDateTime.parse(ra.fechaHora),
            ra.resultado, ra.descripcion, ra.recursoAfectado));
        return out;
    }
}
