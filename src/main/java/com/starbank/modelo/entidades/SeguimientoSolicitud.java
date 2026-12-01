package com.starbank.modelo.entidades;

import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import java.time.LocalDateTime;

/** Entrada inmutable del historial, ordenada por su posición en la solicitud. */
public record SeguimientoSolicitud(LocalDateTime fecha, String actor, EstadoSolicitud estado, String respuesta) {}
