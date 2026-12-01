package com.starbank.cliente.remoto;

import com.starbank.api.dto.*;
import com.starbank.api.json.JsonUtil;
import com.starbank.controlador.gateway.GatewayTransaccion;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.modelo.enumeraciones.TipoTransaccion;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

public class GatewayTransaccionRemoto implements GatewayTransaccion {
    private final RemotoHttp http;
    public GatewayTransaccionRemoto(String baseUrl) { this(baseUrl, HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build()); }
    public GatewayTransaccionRemoto(String baseUrl, HttpClient client) { this.http = new RemotoHttp(baseUrl, client); }
    @Override public Transaccion depositar(Sesion sesion, String numero, BigDecimal monto, String descripcion) {
        OperacionMontoSolicitud req = new OperacionMontoSolicitud();
        req.numeroCuenta = numero; req.monto = monto == null ? null : monto.toPlainString(); req.descripcion = descripcion;
        return RemotoMapper.aTransaccion(JsonUtil.desdeJson(http.post("/api/transacciones/depositos", sesion.obtenerIdentificador(), req), TransaccionRespuesta.class));
    }
    @Override public Transaccion retirar(Sesion sesion, String numero, BigDecimal monto, String descripcion) {
        OperacionMontoSolicitud req = new OperacionMontoSolicitud();
        req.numeroCuenta = numero; req.monto = monto == null ? null : monto.toPlainString(); req.descripcion = descripcion;
        return RemotoMapper.aTransaccion(JsonUtil.desdeJson(http.post("/api/transacciones/retiros", sesion.obtenerIdentificador(), req), TransaccionRespuesta.class));
    }
    @Override public Transaccion transferir(Sesion sesion, String origen, String destino, BigDecimal monto, String descripcion) {
        TransferenciaSolicitud req = new TransferenciaSolicitud();
        req.cuentaOrigen = origen; req.cuentaDestino = destino; req.monto = monto == null ? null : monto.toPlainString(); req.descripcion = descripcion;
        return RemotoMapper.aTransaccion(JsonUtil.desdeJson(http.post("/api/transacciones/transferencias", sesion.obtenerIdentificador(), req), TransaccionRespuesta.class));
    }
    @Override public List<Transaccion> historialCuenta(Sesion sesion, String numero, TipoTransaccion tipo, LocalDateTime desde, LocalDateTime hasta) {
        String ruta = "/api/transacciones/cuenta/" + enc(numero) + query(tipo, desde, hasta);
        return RemotoMapper.aTransacciones(JsonUtil.desdeJsonLista(http.get(ruta, sesion.obtenerIdentificador()), TransaccionRespuesta.class));
    }
    @Override public List<Transaccion> historialCliente(Sesion sesion, TipoTransaccion tipo, LocalDateTime desde, LocalDateTime hasta) {
        String ruta = "/api/transacciones/mias" + query(tipo, desde, hasta);
        return RemotoMapper.aTransacciones(JsonUtil.desdeJsonLista(http.get(ruta, sesion.obtenerIdentificador()), TransaccionRespuesta.class));
    }
    private String query(TipoTransaccion tipo, LocalDateTime desde, LocalDateTime hasta) {
        StringBuilder sb = new StringBuilder();
        if (tipo != null) sb.append(sb.length()==0?"?":"&").append("tipo=").append(enc(tipo.name()));
        if (desde != null) sb.append(sb.length()==0?"?":"&").append("desde=").append(enc(desde.toString()));
        if (hasta != null) sb.append(sb.length()==0?"?":"&").append("hasta=").append(enc(hasta.toString()));
        return sb.toString();
    }
    private String enc(String v) { return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8); }
}
