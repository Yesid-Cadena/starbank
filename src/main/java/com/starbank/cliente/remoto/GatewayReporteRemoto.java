package com.starbank.cliente.remoto;

import com.starbank.api.dto.*;
import com.starbank.api.json.JsonUtil;
import com.starbank.controlador.gateway.GatewayReporte;
import com.starbank.modelo.enumeraciones.TipoReporte;
import com.starbank.utilidades.Validaciones;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class GatewayReporteRemoto implements GatewayReporte {
    private final RemotoHttp http;
    public GatewayReporteRemoto(String base, HttpClient http) { this.http = new RemotoHttp(base, http); }
    public ReporteRespuesta generar(String token, TipoReporte tipo, ReporteFiltros filtros) {
        Validaciones.obligatorio(tipo, "El reporte"); Validaciones.obligatorio(filtros, "Los filtros");
        String ruta = "/api/admin/reportes/" + tipo.name().toLowerCase(Locale.ROOT) + "?"
                + parametro("desde", filtros.desde()) + parametro("hasta", filtros.hasta())
                + parametro("tipo", filtros.tipo()) + parametro("estado", filtros.estado());
        return JsonUtil.desdeJson(http.get(ruta, token), ReporteRespuesta.class);
    }
    private String parametro(String clave, String valor) {
        return valor == null || valor.isBlank() ? "" : clave + "=" + URLEncoder.encode(valor, StandardCharsets.UTF_8) + "&";
    }
}
