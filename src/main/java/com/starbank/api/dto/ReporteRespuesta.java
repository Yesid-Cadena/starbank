package com.starbank.api.dto;

import com.starbank.modelo.reportes.Reporte;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record ReporteRespuesta(String tipo, String generado, List<String> columnas, List<List<String>> filas,
                               Map<String, Long> cantidades, Map<String, BigDecimal> montos) {
    public static ReporteRespuesta desde(Reporte r) {
        return new ReporteRespuesta(r.tipo().name(), r.generado().toString(), r.columnas(), r.filas(), r.cantidades(), r.montos());
    }
}
