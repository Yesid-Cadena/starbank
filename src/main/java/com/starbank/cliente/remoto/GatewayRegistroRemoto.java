package com.starbank.cliente.remoto;

import com.starbank.api.dto.RegistroSolicitud;
import com.starbank.controlador.gateway.GatewayRegistro;
import java.net.http.HttpClient;

public class GatewayRegistroRemoto implements GatewayRegistro {
    private final RemotoHttp http;
    public GatewayRegistroRemoto(String baseUrl) { this(baseUrl, HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build()); }
    public GatewayRegistroRemoto(String baseUrl, HttpClient client) { this.http = new RemotoHttp(baseUrl, client); }
    @Override public void registrar(String identificacion, String nombre, String correo, String telefono, char[] clave) {
        RegistroSolicitud req = new RegistroSolicitud();
        req.identificacion = identificacion; req.nombre = nombre; req.correo = correo; req.telefono = telefono;
        req.clave = clave == null ? null : new String(clave);
        http.post("/api/clientes/registro", null, req);
    }
}
