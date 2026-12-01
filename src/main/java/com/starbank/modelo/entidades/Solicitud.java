package com.starbank.modelo.entidades;

import com.starbank.excepciones.OperacionRechazadaException;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import com.starbank.utilidades.Validaciones;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** RF-16: datos originales inmutables e historial acumulativo de atención. */
public record Solicitud(String identificador, String identificacionCliente, String tipo, String descripcion,
                        LocalDateTime fecha, EstadoSolicitud estado, String administradorAsignado,
                        List<SeguimientoSolicitud> historial) {
    public Solicitud {
        Validaciones.texto(identificador, "El identificador");
        Validaciones.texto(identificacionCliente, "El cliente");
        tipo = Validaciones.textoLimitado(tipo, "El tipo", 80);
        descripcion = Validaciones.textoLimitado(descripcion, "La descripción", 4000);
        Validaciones.obligatorio(fecha, "La fecha");
        Validaciones.obligatorio(estado, "El estado");
        historial = List.copyOf(historial);
        if (historial.isEmpty()) throw new IllegalArgumentException("La solicitud requiere historial.");
    }

    public int version() { return historial.size() - 1; }

    public Solicitud cambiarEstado(EstadoSolicitud nuevo, String administrador, LocalDateTime ahora) {
        Validaciones.obligatorio(nuevo, "El estado");
        boolean tomar = estado == EstadoSolicitud.REGISTRADA && nuevo == EstadoSolicitud.EN_ATENCION;
        boolean resolver = estado == EstadoSolicitud.EN_ATENCION && nuevo == EstadoSolicitud.RESUELTA;
        if (!tomar && !resolver) throw new OperacionRechazadaException("Transición no permitida. Use Registrada → En atención → Resuelta.");
        return agregar(nuevo, administrador, "", ahora, tomar ? administrador : administradorAsignado);
    }

    public Solicitud responder(String administrador, String respuesta, LocalDateTime ahora) {
        if (estado != EstadoSolicitud.EN_ATENCION) {
            throw new OperacionRechazadaException("Solo se puede responder una solicitud en atención.");
        }
        return agregar(estado, administrador, Validaciones.textoLimitado(respuesta, "La respuesta", 4000), ahora, administradorAsignado);
    }

    private Solicitud agregar(EstadoSolicitud nuevo, String actor, String respuesta, LocalDateTime ahora, String asignado) {
        var entradas = new ArrayList<>(historial);
        entradas.add(new SeguimientoSolicitud(ahora, actor, nuevo, respuesta));
        return new Solicitud(identificador, identificacionCliente, tipo, descripcion, fecha, nuevo, asignado, entradas);
    }
}
