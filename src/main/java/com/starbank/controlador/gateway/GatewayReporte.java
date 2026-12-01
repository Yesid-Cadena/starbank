package com.starbank.controlador.gateway;

import com.starbank.api.dto.*;
import com.starbank.modelo.enumeraciones.TipoReporte;

public interface GatewayReporte {
    ReporteRespuesta generar(String token, TipoReporte tipo, ReporteFiltros filtros);
}
