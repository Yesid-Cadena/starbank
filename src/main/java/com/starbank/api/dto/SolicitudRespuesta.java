package com.starbank.api.dto;

import com.starbank.modelo.entidades.Solicitud;
import java.util.List;

public record SolicitudRespuesta(String identificador, String identificacionCliente, String tipo,
                                 String descripcion, String fecha, String estado, String administradorAsignado,
                                 int version, List<Seguimiento> historial) {
    public record Seguimiento(String fecha, String actor, String estado, String respuesta) {}

    public static SolicitudRespuesta desde(Solicitud s) {
        return new SolicitudRespuesta(s.identificador(), s.identificacionCliente(), s.tipo(), s.descripcion(),
                s.fecha().toString(), s.estado().name(), s.administradorAsignado(), s.version(),
                s.historial().stream().map(h -> new Seguimiento(h.fecha().toString(), h.actor(), h.estado().name(), h.respuesta())).toList());
    }
}
