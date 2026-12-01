package com.starbank.cliente.remoto;

import com.starbank.api.dto.*;
import com.starbank.api.json.JsonUtil;
import com.starbank.controlador.gateway.GatewaySolicitud;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class GatewaySolicitudRemoto implements GatewaySolicitud {
    private final RemotoHttp http;
    public GatewaySolicitudRemoto(String url, HttpClient http) { this.http = new RemotoHttp(url, http); }
    public SolicitudRespuesta crear(String token, String tipo, String descripcion) {
        return dto(http.post("/api/solicitudes", token, new SolicitudCreacion(tipo, descripcion)));
    }
    public List<SolicitudRespuesta> propias(String token) {
        return JsonUtil.desdeJsonLista(http.get("/api/solicitudes/mias", token), SolicitudRespuesta.class);
    }
    public SolicitudRespuesta propia(String token, String id) { return dto(http.get("/api/solicitudes/" + cod(id), token)); }
    public List<SolicitudRespuesta> listar(String token) {
        return JsonUtil.desdeJsonLista(http.get("/api/admin/solicitudes", token), SolicitudRespuesta.class);
    }
    public SolicitudRespuesta consultar(String token, String id) { return dto(http.get(ruta(id), token)); }
    public SolicitudRespuesta responder(String token, String id, String respuesta, int version) {
        return dto(http.post(ruta(id) + "/respuesta", token, new SolicitudAtencion(null, respuesta, version)));
    }
    public SolicitudRespuesta cambiarEstado(String token, String id, EstadoSolicitud estado, int version) {
        return dto(http.put(ruta(id) + "/estado", token, new SolicitudAtencion(estado == null ? null : estado.name(), null, version)));
    }
    private String ruta(String id) { return "/api/admin/solicitudes/" + cod(id); }
    private String cod(String id) { return URLEncoder.encode(id, StandardCharsets.UTF_8); }
    private SolicitudRespuesta dto(String json) { return JsonUtil.desdeJson(json, SolicitudRespuesta.class); }
}
