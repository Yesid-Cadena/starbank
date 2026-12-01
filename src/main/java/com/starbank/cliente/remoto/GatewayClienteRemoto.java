package com.starbank.cliente.remoto;

import com.starbank.api.dto.PerfilActualizacionSolicitud;
import com.starbank.api.dto.UsuarioRespuesta;
import com.starbank.api.json.JsonUtil;
import com.starbank.controlador.gateway.GatewayCliente;
import com.starbank.modelo.entidades.Cliente;
import com.starbank.modelo.entidades.Sesion;
import java.net.http.HttpClient;

public class GatewayClienteRemoto implements GatewayCliente {
    private final RemotoHttp http;
    public GatewayClienteRemoto(String baseUrl) { this(baseUrl, HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build()); }
    public GatewayClienteRemoto(String baseUrl, HttpClient client) { this.http = new RemotoHttp(baseUrl, client); }
    @Override public Cliente consultarPerfil(Sesion sesion) {
        String body = http.get("/api/clientes/perfil", sesion.obtenerIdentificador());
        return RemotoMapper.aCliente(JsonUtil.desdeJson(body, UsuarioRespuesta.class));
    }
    @Override public Cliente actualizarPerfil(Sesion sesion, String nombre, String correo, String telefono) {
        PerfilActualizacionSolicitud req = new PerfilActualizacionSolicitud();
        req.nombre = nombre; req.correo = correo; req.telefono = telefono;
        String body = http.put("/api/clientes/perfil", sesion.obtenerIdentificador(), req);
        return RemotoMapper.aCliente(JsonUtil.desdeJson(body, UsuarioRespuesta.class));
    }
}
