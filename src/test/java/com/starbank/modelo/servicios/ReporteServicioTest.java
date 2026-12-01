package com.starbank.modelo.servicios;

import com.starbank.excepciones.*;
import com.starbank.modelo.enumeraciones.TipoReporte;
import com.starbank.modelo.reportes.FiltroReporte;
import com.starbank.soporte.BancoPrueba;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class ReporteServicioTest extends BancoPrueba {
    private final ReporteServicio reportes = configuracion.obtenerReportes();
    private final String admin = sesionAdmin.obtenerIdentificador();

    @Test void cantidadesImportesExactosYTransferenciasUnaSolaVez() {
        var ana = iniciarSesion("ana@example.com");
        operaciones.depositar(ana, origen, new BigDecimal("100.15"), "Depósito");
        operaciones.retirar(ana, origen, new BigDecimal("10.05"), "Retiro");
        operaciones.transferir(ana, origen, destino, new BigDecimal("30.10"), "Transferencia");
        var r = reportes.generar(admin, TipoReporte.TRANSACCIONES, FiltroReporte.todos());
        assertEquals(3, r.filas().size());
        assertEquals(1L, r.cantidades().get("TRANSFERENCIA"));
        assertEquals(new BigDecimal("100.15"), r.montos().get("DEPOSITO completadas (COP)"));
        assertEquals(new BigDecimal("10.05"), r.montos().get("RETIRO completadas (COP)"));
        assertEquals(new BigDecimal("30.10"), r.montos().get("TRANSFERENCIA completadas (COP)"));
        var cuentas = reportes.generar(admin, TipoReporte.CUENTAS, FiltroReporte.todos());
        assertEquals(new BigDecimal("90.10"), cuentas.montos().get("Saldo actual de cuentas (COP)"));
        assertEquals(2L, reportes.generar(admin, TipoReporte.CLIENTES, FiltroReporte.todos()).cantidades().get("Registros"));
    }

    @Test void filtrosInclusivosResultadosVaciosYValidaciones() {
        var ana = iniciarSesion("ana@example.com");
        var t = operaciones.depositar(ana, origen, new BigDecimal("0.01"), "Centavo");
        LocalDate fecha = t.obtenerFechaHora().toLocalDate();
        var r = reportes.generar(admin, TipoReporte.TRANSACCIONES, new FiltroReporte(fecha, fecha, "DEPOSITO", "COMPLETADA"));
        assertEquals(1, r.filas().size());
        var vacio = reportes.generar(admin, TipoReporte.TRANSACCIONES, new FiltroReporte(fecha.plusDays(1), null, null, null));
        assertTrue(vacio.filas().isEmpty()); assertEquals(new BigDecimal("0.00"), vacio.montos().get("DEPOSITO completadas (COP)"));
        assertTrue(reportes.generar(admin, TipoReporte.TRANSACCIONES, new FiltroReporte(null, null, null, "RECHAZADA")).filas().isEmpty());
        assertThrows(ValidacionException.class, () -> new FiltroReporte(fecha, fecha.minusDays(1), null, null));
        assertThrows(ValidacionException.class, () -> reportes.generar(admin, TipoReporte.CLIENTES, new FiltroReporte(null, null, "AHORROS", null)));
        assertThrows(ValidacionException.class, () -> reportes.generar(admin, TipoReporte.CUENTAS, new FiltroReporte(null, null, null, "INVENTADO")));
    }

    @Test void seguridadYRegistroDeGeneracion() {
        String ana = iniciarSesionId("ana@example.com");
        assertThrows(AccesoDenegadoException.class, () -> reportes.generar(ana, TipoReporte.CLIENTES, FiltroReporte.todos()));
        assertThrows(SesionInvalidaException.class, () -> reportes.generar("invalida", TipoReporte.CLIENTES, FiltroReporte.todos()));
        reportes.generar(admin, TipoReporte.CLIENTES, FiltroReporte.todos());
        var actividad = reportes.generar(admin, TipoReporte.ACTIVIDAD, new FiltroReporte(null, null, "REPORTE_GENERADO", "EXITOSO"));
        assertEquals(1, actividad.filas().size());
        assertEquals("CLIENTES", actividad.filas().getFirst().get(5));
    }
}
