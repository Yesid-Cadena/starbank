package com.starbank.servidor;

import com.starbank.api.dto.ReporteFiltros;
import com.starbank.cliente.remoto.GatewayReporteRemoto;
import com.starbank.controlador.gateway.GatewayReporteLocal;
import com.starbank.excepciones.*;
import com.starbank.modelo.enumeraciones.TipoReporte;
import com.starbank.soporte.BancoPrueba;
import org.junit.jupiter.api.Test;
import java.net.http.HttpClient;
import static org.junit.jupiter.api.Assertions.*;

class ServidorReportesTest extends BancoPrueba {
    @Test void endpointsDtoYFiltrosRemotos() throws Exception {
        var servidor = new StarBankServidor(configuracion, 0); servidor.iniciar();
        try (var http = HttpClient.newHttpClient()) {
            var remoto = new GatewayReporteRemoto("http://127.0.0.1:" + servidor.obtenerPuerto(), http);
            var local = new GatewayReporteLocal(configuracion);
            String admin = sesionAdmin.obtenerIdentificador();
            var filtros = new ReporteFiltros(null, null, null, null);
            for (TipoReporte tipo : TipoReporte.values()) {
                var r = remoto.generar(admin, tipo, filtros);
                assertEquals(tipo.name(), r.tipo());
                assertFalse(r.columnas().isEmpty());
                if (tipo != TipoReporte.ACTIVIDAD) {
                    var l = local.generar(admin, tipo, filtros);
                    assertEquals(l.filas(), r.filas()); assertEquals(l.montos(), r.montos());
                    assertEquals(l.cantidades(), r.cantidades());
                }
            }
            assertThrows(AccesoDenegadoException.class, () -> remoto.generar(iniciarSesionId("ana@example.com"), TipoReporte.CLIENTES, filtros));
            assertThrows(SesionInvalidaException.class, () -> remoto.generar("invalida", TipoReporte.CLIENTES, filtros));
            assertThrows(ValidacionException.class, () -> remoto.generar(admin, TipoReporte.CUENTAS, new ReporteFiltros("mal", null, null, null)));
            assertThrows(ValidacionException.class, () -> remoto.generar(admin, TipoReporte.CUENTAS, new ReporteFiltros("2026-12-31", "2026-01-01", null, null)));
            assertThrows(ValidacionException.class, () -> remoto.generar(admin, TipoReporte.TRANSACCIONES, new ReporteFiltros(null, null, "OTRO", null)));
        } finally { servidor.detener(); }
    }
}
