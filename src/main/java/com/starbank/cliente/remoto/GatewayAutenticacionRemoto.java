package com.starbank.cliente.remoto;

import com.starbank.api.dto.ErrorRespuesta;
import com.starbank.api.dto.LoginSolicitud;
import com.starbank.api.dto.SesionRespuesta;
import com.starbank.api.dto.UsuarioRespuesta;
import com.starbank.api.json.JsonUtil;
import com.starbank.controlador.gateway.GatewayAutenticacion;
import com.starbank.controlador.gateway.ResultadoLogin;
import com.starbank.excepciones.*;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Usuario;
import com.starbank.modelo.enumeraciones.EstadoUsuario;
import com.starbank.modelo.enumeraciones.Rol;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;

public class GatewayAutenticacionRemoto implements GatewayAutenticacion {
    private final String baseUrl;
    private final HttpClient http;

    public GatewayAutenticacionRemoto(String baseUrl) {
        this(baseUrl, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
    }

    public GatewayAutenticacionRemoto(String baseUrl, HttpClient http) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.http = http;
    }

    @Override
    public ResultadoLogin iniciarSesion(String correo, char[] clave) {
        LoginSolicitud req = new LoginSolicitud();
        req.correo = correo;
        req.clave = clave == null ? null : new String(clave);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/auth/login"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(JsonUtil.aJson(req)))
                    .build();
            HttpResponse<String> resp = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                SesionRespuesta sr = JsonUtil.desdeJson(resp.body(), SesionRespuesta.class);
                return aResultado(sr);
            }
            throw mapearError(resp);
        } catch (RuntimeException e) {
            throw e;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new PersistenciaException("No se pudo conectar con el servidor StarBank.", e);
        }
    }

    @Override
    public void cerrarSesion(String tokenSesion) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/auth/logout"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + tokenSesion)
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<String> resp = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) return;
            throw mapearError(resp);
        } catch (RuntimeException e) {
            throw e;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new PersistenciaException("No se pudo conectar con el servidor StarBank.", e);
        }
    }

    @Override
    public Usuario obtenerUsuario(String tokenSesion) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/auth/yo"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + tokenSesion)
                    .GET()
                    .build();
            HttpResponse<String> resp = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                SesionRespuesta sr = JsonUtil.desdeJson(resp.body(), SesionRespuesta.class);
                return aUsuario(sr.usuario);
            }
            throw mapearError(resp);
        } catch (RuntimeException e) {
            throw e;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new PersistenciaException("No se pudo conectar con el servidor StarBank.", e);
        }
    }

    @Override
    public ResultadoLogin cambiarClave(String tokenSesion, char[] claveActual, char[] claveNueva) {
        com.starbank.api.dto.CambioClaveSolicitud req = new com.starbank.api.dto.CambioClaveSolicitud();
        req.claveActual = claveActual == null ? null : new String(claveActual);
        req.claveNueva = claveNueva == null ? null : new String(claveNueva);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/auth/clave"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .header("Authorization", "Bearer " + tokenSesion)
                    .POST(HttpRequest.BodyPublishers.ofString(JsonUtil.aJson(req)))
                    .build();
            HttpResponse<String> resp = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                SesionRespuesta sr = JsonUtil.desdeJson(resp.body(), SesionRespuesta.class);
                return aResultado(sr);
            }
            throw mapearError(resp);
        } catch (RuntimeException e) {
            throw e;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new PersistenciaException("No se pudo conectar con el servidor StarBank.", e);
        }
    }

    private ResultadoLogin aResultado(SesionRespuesta sr) {
        Usuario usuario = aUsuario(sr.usuario);
        LocalDateTime exp = sr.expiraEn == null ? LocalDateTime.now().plusMinutes(15) : LocalDateTime.parse(sr.expiraEn);
        LocalDateTime ahora = LocalDateTime.now();
        Sesion sesion = new Sesion(sr.tokenSesion, usuario.obtenerIdentificacion(), ahora, ahora, exp, true);
        return new ResultadoLogin(sesion, usuario);
    }

    private Usuario aUsuario(UsuarioRespuesta ur) {
        if (ur == null) throw new PersistenciaException("Respuesta inválida del servidor.");
        Rol rol = Rol.valueOf(ur.rol);
        EstadoUsuario estado = EstadoUsuario.valueOf(ur.estado);
        return new UsuarioRemoto(ur.identificacion, ur.nombre, ur.correo, ur.telefono, rol, estado);
    }

    private RuntimeException mapearError(HttpResponse<String> resp) {
        String mensaje = "Error de comunicación con el servidor.";
        String codigo = null;
        try {
            ErrorRespuesta er = JsonUtil.desdeJson(resp.body(), ErrorRespuesta.class);
            if (er != null) { mensaje = er.mensaje != null ? er.mensaje : mensaje; codigo = er.codigo; }
        } catch (Exception ignorada) { }
        if ("AUTENTICACION".equals(codigo) || resp.statusCode() == 401 && !"SESION_EXPIRADA".equals(codigo) && !"SESION_INVALIDA".equals(codigo)) {
            if ("SESION_EXPIRADA".equals(codigo)) return new SesionExpiradaException(mensaje);
            if ("SESION_INVALIDA".equals(codigo)) return new SesionInvalidaException(mensaje);
            if (resp.statusCode() == 401 && codigo == null) return new SesionInvalidaException(mensaje);
            return new AutenticacionException(mensaje);
        }
        if ("SESION_EXPIRADA".equals(codigo)) return new SesionExpiradaException(mensaje);
        if ("SESION_INVALIDA".equals(codigo)) return new SesionInvalidaException(mensaje);
        if ("ACCESO_DENEGADO".equals(codigo) || resp.statusCode() == 403) return new AccesoDenegadoException(mensaje);
        if ("VALIDACION".equals(codigo) || resp.statusCode() == 400) return new ValidacionException(mensaje);
        if ("NO_ENCONTRADO".equals(codigo) || resp.statusCode() == 404) return new RegistroNoEncontradoException(mensaje);
        return new PersistenciaException(mensaje);
    }
}
