package com.starbank.modelo.reportes;

import com.starbank.modelo.enumeraciones.TipoReporte;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Resultado calculado en el servicio. Las vistas solo representan columnas y métricas. */
public record Reporte(TipoReporte tipo, LocalDateTime generado, List<String> columnas,
                      List<List<String>> filas, Map<String, Long> cantidades, Map<String, BigDecimal> montos) {
    public Reporte {
        columnas = List.copyOf(columnas);
        filas = filas.stream().map(List::copyOf).toList();
        cantidades = Map.copyOf(cantidades); montos = Map.copyOf(montos);
    }
}
