package com.starbank.controlador.gateway;

import com.starbank.api.dto.SolicitudRespuesta;
import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import com.starbank.modelo.servicios.SolicitudServicio;
import java.util.List;

public final class GatewaySolicitudLocal implements GatewaySolicitud {
    private final SolicitudServicio servicio;
    public GatewaySolicitudLocal(ConfiguracionServicios config) { servicio = config.obtenerSolicitudes(); }
    public SolicitudRespuesta crear(String token, String tipo, String descripcion) {
        return SolicitudRespuesta.desde(servicio.crear(token, tipo, descripcion));
    }
    public List<SolicitudRespuesta> propias(String token) { return servicio.propias(token).stream().map(SolicitudRespuesta::desde).toList(); }
    public SolicitudRespuesta propia(String token, String id) { return SolicitudRespuesta.desde(servicio.propia(token, id)); }
    public List<SolicitudRespuesta> listar(String token) { return servicio.listar(token).stream().map(SolicitudRespuesta::desde).toList(); }
    public SolicitudRespuesta consultar(String token, String id) { return SolicitudRespuesta.desde(servicio.consultar(token, id)); }
    public SolicitudRespuesta responder(String token, String id, String respuesta, int version) {
        return SolicitudRespuesta.desde(servicio.responder(token, id, respuesta, version));
    }
    public SolicitudRespuesta cambiarEstado(String token, String id, EstadoSolicitud estado, int version) {
        return SolicitudRespuesta.desde(servicio.cambiarEstado(token, id, estado, version));
    }
}
