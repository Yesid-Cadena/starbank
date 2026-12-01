package com.starbank.modelo.servicios;

import com.starbank.modelo.entidades.*;
import com.starbank.modelo.enumeraciones.*;
import com.starbank.modelo.reportes.*;
import com.starbank.modelo.repositorios.*;
import com.starbank.utilidades.Validaciones;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

/** NI-11 / RU-20: información consolidada real, sin persistir informes derivados. */
public final class ReporteServicio {
    private final UsuarioRepositorio usuarios;
    private final CuentaRepositorio cuentas;
    private final TransaccionRepositorio transacciones;
    private final ActividadRepositorio actividades;
    private final UnidadTrabajo trabajo;
    private final AutorizacionServicio autorizacion;
    private final AuditoriaServicio auditoria;
    private final Clock reloj;

    public ReporteServicio(UsuarioRepositorio usuarios, CuentaRepositorio cuentas, TransaccionRepositorio transacciones,
                           ActividadRepositorio actividades, UnidadTrabajo trabajo, AutorizacionServicio autorizacion,
                           AuditoriaServicio auditoria, Clock reloj) {
        this.usuarios = usuarios; this.cuentas = cuentas; this.transacciones = transacciones; this.actividades = actividades;
        this.trabajo = trabajo; this.autorizacion = autorizacion; this.auditoria = auditoria; this.reloj = reloj;
    }

    public Reporte generar(String token, TipoReporte tipo, FiltroReporte filtro) {
        Usuario admin = autorizacion.exigirAdministrador(token);
        Validaciones.obligatorio(tipo, "El reporte");
        Validaciones.obligatorio(filtro, "Los filtros").validar(tipo);
        Reporte reporte = trabajo.consultarConsistente(() -> calcular(tipo, filtro));
        auditoria.registrar(admin.obtenerIdentificacion(), "REPORTE_GENERADO", "EXITOSO",
                "Reporte " + tipo + "; registros: " + reporte.filas().size(), tipo.name());
        return reporte;
    }

    private Reporte calcular(TipoReporte tipo, FiltroReporte filtro) {
        List<String> columnas;
        List<List<String>> filas = new ArrayList<>();
        Map<String, Long> cantidades = new LinkedHashMap<>();
        Map<String, BigDecimal> montos = new LinkedHashMap<>();
        switch (tipo) {
            case CLIENTES -> {
                columnas = List.of("Identificación", "Nombre", "Correo", "Teléfono", "Estado", "Fecha de registro");
                for (Usuario u : usuarios.listar()) {
                    if (u.obtenerRol() != Rol.CLIENTE || !filtro.incluye(u.obtenerFechaRegistro(), null, u.obtenerEstado().name())) continue;
                    filas.add(List.of(u.obtenerIdentificacion(), u.obtenerNombre(), u.obtenerCorreo(), u.obtenerTelefono(),
                            u.obtenerEstado().name(), u.obtenerFechaRegistro().toString()));
                    contar(cantidades, u.obtenerEstado().name());
                }
            }
            case CUENTAS -> {
                columnas = List.of("Número", "Cliente", "Titular", "Tipo", "Estado", "Saldo actual (COP)", "Fecha de creación");
                montos.put("Saldo actual de cuentas (COP)", new BigDecimal("0.00"));
                for (Cuenta c : cuentas.listar()) {
                    if (!filtro.incluye(c.obtenerFechaCreacion(), c.obtenerTipoCuenta().name(), c.obtenerEstado().name())) continue;
                    filas.add(List.of(c.obtenerNumeroCuenta(), c.obtenerCliente().obtenerIdentificacion(), c.obtenerCliente().obtenerNombre(),
                            c.obtenerTipoCuenta().name(), c.obtenerEstado().name(), c.consultarSaldo().toPlainString(), c.obtenerFechaCreacion().toString()));
                    contar(cantidades, c.obtenerEstado().name());
                    montos.merge("Saldo actual de cuentas (COP)", c.consultarSaldo(), BigDecimal::add);
                }
            }
            case TRANSACCIONES -> {
                columnas = List.of("Identificador", "Fecha", "Tipo", "Origen", "Destino", "Monto (COP)", "Estado", "Descripción");
                for (TipoTransaccion t : TipoTransaccion.values()) {
                    cantidades.put(t.name(), 0L);
                    montos.put(t.name() + " completadas (COP)", new BigDecimal("0.00"));
                }
                // Se consulta el registro global, no la unión de movimientos de origen y destino.
                Set<String> vistos = new HashSet<>();
                for (Transaccion t : transacciones.listar()) {
                    if (!filtro.incluye(t.obtenerFechaHora(), t.obtenerTipo().name(), t.obtenerEstado().name())
                            || !vistos.add(t.obtenerIdentificador())) continue;
                    filas.add(List.of(t.obtenerIdentificador(), t.obtenerFechaHora().toString(), t.obtenerTipo().name(),
                            texto(t.obtenerCuentaOrigen()), texto(t.obtenerCuentaDestino()), t.obtenerMonto().toPlainString(),
                            t.obtenerEstado().name(), t.obtenerDescripcion()));
                    contar(cantidades, t.obtenerTipo().name());
                    if (t.obtenerEstado() == EstadoTransaccion.COMPLETADA)
                        montos.merge(t.obtenerTipo().name() + " completadas (COP)", t.obtenerMonto(), BigDecimal::add);
                }
            }
            case ACTIVIDAD -> {
                columnas = List.of("Identificador", "Usuario", "Fecha", "Actividad", "Resultado", "Recurso", "Descripción");
                for (RegistroActividad a : actividades.listar()) {
                    if (!filtro.incluye(a.obtenerFechaHora(), a.obtenerTipoActividad(), a.obtenerResultado())) continue;
                    filas.add(List.of(a.obtenerIdentificador(), texto(a.obtenerIdentificacionUsuario()), a.obtenerFechaHora().toString(),
                            a.obtenerTipoActividad(), a.obtenerResultado(), texto(a.obtenerRecursoAfectado()), a.obtenerDescripcion()));
                    contar(cantidades, a.obtenerResultado());
                }
            }
            default -> throw new IllegalArgumentException("Reporte desconocido.");
        }
        cantidades.put("Registros", (long) filas.size());
        return new Reporte(tipo, LocalDateTime.now(reloj), columnas, filas, cantidades, montos);
    }

    private static void contar(Map<String, Long> cantidades, String nombre) { cantidades.merge(nombre, 1L, Long::sum); }
    private static String texto(String valor) { return valor == null ? "" : valor; }
}
