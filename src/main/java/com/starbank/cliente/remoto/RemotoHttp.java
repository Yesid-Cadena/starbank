package com.starbank.cliente.remoto;

import com.starbank.api.dto.ErrorRespuesta;
import com.starbank.api.json.JsonUtil;
import com.starbank.excepciones.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

final class RemotoHttp {
    private final String baseUrl;
    private final HttpClient http;

    RemotoHttp(String baseUrl, HttpClient http) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.http = http;
    }

    String get(String ruta, String token) { return enviar("GET", ruta, token, null); }
    String post(String ruta, String token, Object body) { return enviar("POST", ruta, token, body); }
    String put(String ruta, String token, Object body) { return enviar("PUT", ruta, token, body); }

    private String enviar(String metodo, String ruta, String token, Object body) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + ruta))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json");
            if (token != null && !token.isBlank()) b.header("Authorization", "Bearer " + token);
            if (body != null) {
                b.header("Content-Type", "application/json; charset=utf-8");
                b.method(metodo, HttpRequest.BodyPublishers.ofString(JsonUtil.aJson(body)));
            } else if ("POST".equals(metodo) || "PUT".equals(metodo)) {
                b.method(metodo, HttpRequest.BodyPublishers.noBody());
            } else {
                b.GET();
            }
            HttpResponse<String> resp = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) return resp.body();
            throw mapearError(resp);
        } catch (RuntimeException e) {
            throw e;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new PersistenciaException("No se pudo conectar con el servidor StarBank.", e);
        }
    }

    RuntimeException mapearError(HttpResponse<String> resp) {
        String mensaje = "Error de comunicación con el servidor.";
        String codigo = null;
        try {
            ErrorRespuesta er = JsonUtil.desdeJson(resp.body(), ErrorRespuesta.class);
            if (er != null) { mensaje = er.mensaje != null ? er.mensaje : mensaje; codigo = er.codigo; }
        } catch (Exception ignorada) { }
        if ("SESION_EXPIRADA".equals(codigo)) return new SesionExpiradaException(mensaje);
        if ("SESION_INVALIDA".equals(codigo)) return new SesionInvalidaException(mensaje);
        if ("AUTENTICACION".equals(codigo)) return new AutenticacionException(mensaje);
        if (resp.statusCode() == 401) return new AutenticacionException(mensaje);
        if ("ACCESO_DENEGADO".equals(codigo) || resp.statusCode() == 403) return new AccesoDenegadoException(mensaje);
        if ("VALIDACION".equals(codigo) || resp.statusCode() == 400) return new ValidacionException(mensaje);
        if ("NO_ENCONTRADO".equals(codigo) || resp.statusCode() == 404) return new RegistroNoEncontradoException(mensaje);
        if ("CONFLICTO".equals(codigo) || resp.statusCode() == 409) return new RegistroDuplicadoException(mensaje);
        if ("OPERACION_RECHAZADA".equals(codigo) || resp.statusCode() == 422) return new OperacionRechazadaException(mensaje);
        return new PersistenciaException(mensaje);
    }
}
