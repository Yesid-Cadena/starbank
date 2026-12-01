package com.starbank.controlador.gateway;

import com.starbank.api.dto.*;
import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.modelo.enumeraciones.TipoReporte;
import com.starbank.utilidades.Validaciones;

public final class GatewayReporteLocal implements GatewayReporte {
    private final ConfiguracionServicios config;
    public GatewayReporteLocal(ConfiguracionServicios config) { this.config = config; }
    public ReporteRespuesta generar(String token, TipoReporte tipo, ReporteFiltros filtros) {
        config.obtenerAutorizacion().exigirAdministrador(token);
        return ReporteRespuesta.desde(config.obtenerReportes().generar(token, tipo,
                Validaciones.obligatorio(filtros, "Los filtros").aFiltro()));
    }
}
