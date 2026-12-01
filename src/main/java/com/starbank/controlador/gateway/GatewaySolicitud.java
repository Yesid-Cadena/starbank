package com.starbank.controlador.gateway;

import com.starbank.api.dto.SolicitudRespuesta;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import java.util.List;

public interface GatewaySolicitud {
    SolicitudRespuesta crear(String token, String tipo, String descripcion);
    List<SolicitudRespuesta> propias(String token);
    SolicitudRespuesta propia(String token, String id);
    List<SolicitudRespuesta> listar(String token);
    SolicitudRespuesta consultar(String token, String id);
    SolicitudRespuesta responder(String token, String id, String respuesta, int version);
    SolicitudRespuesta cambiarEstado(String token, String id, EstadoSolicitud estado, int version);
}
