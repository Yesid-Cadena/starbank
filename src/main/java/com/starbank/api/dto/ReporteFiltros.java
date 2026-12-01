package com.starbank.api.dto;

import com.starbank.modelo.reportes.FiltroReporte;
import java.time.LocalDate;

public record ReporteFiltros(String desde, String hasta, String tipo, String estado) {
    public FiltroReporte aFiltro() {
        return new FiltroReporte(fecha(desde), fecha(hasta), tipo, estado);
    }
    private LocalDate fecha(String texto) { return texto == null || texto.isBlank() ? null : LocalDate.parse(texto); }
}
