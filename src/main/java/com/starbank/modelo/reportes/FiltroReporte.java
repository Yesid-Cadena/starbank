package com.starbank.modelo.reportes;

import com.starbank.excepciones.ValidacionException;
import com.starbank.modelo.enumeraciones.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

public record FiltroReporte(LocalDate desde, LocalDate hasta, String tipo, String estado) {
    public static FiltroReporte todos() { return new FiltroReporte(null, null, null, null); }

    public FiltroReporte {
        tipo = tipo == null || tipo.isBlank() ? null : tipo.strip();
        estado = estado == null || estado.isBlank() ? null : estado.strip();
        if (desde != null && hasta != null && desde.isAfter(hasta))
            throw new ValidacionException("La fecha inicial no puede ser posterior a la final.");
    }

    public void validar(TipoReporte reporte) {
        try {
            switch (reporte) {
                case CLIENTES -> {
                    if (tipo != null) throw new IllegalArgumentException();
                    if (estado != null) EstadoUsuario.valueOf(estado);
                }
                case CUENTAS -> {
                    if (tipo != null) TipoCuenta.valueOf(tipo);
                    if (estado != null) EstadoCuenta.valueOf(estado);
                }
                case TRANSACCIONES -> {
                    if (tipo != null) TipoTransaccion.valueOf(tipo);
                    if (estado != null) EstadoTransaccion.valueOf(estado);
                }
                case ACTIVIDAD -> {
                    if (tipo != null && !tipo.matches("[A-Z_]{1,80}")) throw new IllegalArgumentException();
                    if (estado != null && !Set.of("EXITOSO", "RECHAZADO", "FALLIDO", "ERROR").contains(estado))
                        throw new IllegalArgumentException();
                }
            }
        } catch (IllegalArgumentException e) { throw new ValidacionException("Tipo o estado de filtro inválido para " + reporte + "."); }
    }

    public boolean incluye(LocalDateTime fecha, String tipoActual, String estadoActual) {
        LocalDate dia = fecha.toLocalDate();
        return (desde == null || !dia.isBefore(desde)) && (hasta == null || !dia.isAfter(hasta))
                && (tipo == null || tipo.equals(tipoActual)) && (estado == null || estado.equals(estadoActual));
    }
}
