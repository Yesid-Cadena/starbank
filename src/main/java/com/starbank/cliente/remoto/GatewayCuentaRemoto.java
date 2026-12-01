package com.starbank.cliente.remoto;

import com.starbank.api.dto.CuentaCreacionSolicitud;
import com.starbank.api.dto.CuentaRespuesta;
import com.starbank.api.json.JsonUtil;
import com.starbank.controlador.gateway.GatewayCuenta;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.util.List;

public class GatewayCuentaRemoto implements GatewayCuenta {
    private final RemotoHttp http;
    public GatewayCuentaRemoto(String baseUrl) { this(baseUrl, HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build()); }
    public GatewayCuentaRemoto(String baseUrl, HttpClient client) { this.http = new RemotoHttp(baseUrl, client); }
    @Override public List<Cuenta> consultarPorCliente(Sesion sesion) {
        String body = http.get("/api/cuentas", sesion.obtenerIdentificador());
        return RemotoMapper.aCuentas(JsonUtil.desdeJsonLista(body, CuentaRespuesta.class));
    }
    @Override public Cuenta abrirCuentaPropia(Sesion sesion, TipoCuenta tipo) {
        CuentaCreacionSolicitud req = new CuentaCreacionSolicitud();
        req.tipo = tipo == null ? null : tipo.name();
        String body = http.post("/api/cuentas", sesion.obtenerIdentificador(), req);
        return RemotoMapper.aCuenta(JsonUtil.desdeJson(body, CuentaRespuesta.class));
    }
    @Override public BigDecimal consultarSaldo(Sesion sesion, String numeroCuenta) {
        String body = http.get("/api/cuentas/" + numeroCuenta + "/saldo", sesion.obtenerIdentificador());
        com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(body).getAsJsonObject();
        return new BigDecimal(json.get("saldo").getAsString());
    }
}
