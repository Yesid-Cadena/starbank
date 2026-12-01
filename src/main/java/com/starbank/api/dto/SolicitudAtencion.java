package com.starbank.api.dto;

/** La versión evita sobrescribir una atención concurrente. */
public record SolicitudAtencion(String estado, String respuesta, Integer version) {}
