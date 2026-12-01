package com.starbank.controlador.gateway;

import com.starbank.api.dto.RegistroActividadRespuesta;
import com.starbank.api.dto.ResumenAdminRespuesta;
import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.modelo.entidades.*;
import com.starbank.modelo.enumeraciones.EstadoCuenta;
import com.starbank.modelo.enumeraciones.EstadoUsuario;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import java.util.*;

public class GatewayAdminLocal implements GatewayAdmin {
    private final ConfiguracionServicios config;
    public GatewayAdminLocal(ConfiguracionServicios config) { this.config = config; }

    @Override public ResumenAdminRespuesta resumen(Sesion sesion) {
        List<Cliente> clientes = listarClientes(sesion);
        List<Cuenta> cuentas = listarCuentas(sesion);
        List<Transaccion> txs = listarTransacciones(sesion);
        List<RegistroActividad> acts = listarAuditoria(sesion);
        ResumenAdminRespuesta r = new ResumenAdminRespuesta();
        r.totalClientes = clientes.size();
        r.clientesActivos = (int) clientes.stream().filter(c -> c.obtenerEstado() == EstadoUsuario.ACTIVO).count();
        r.clientesInactivos = r.totalClientes - r.clientesActivos;
        r.totalCuentas = cuentas.size();
        r.cuentasActivas = (int) cuentas.stream().filter(c -> c.obtenerEstado() == EstadoCuenta.ACTIVA).count();
        r.cuentasBloqueadas = r.totalCuentas - r.cuentasActivas;
        r.totalTransacciones = txs.size();
        int from = Math.max(0, acts.size() - 8);
        r.actividadReciente = new ArrayList<>();
        for (RegistroActividad a : acts.subList(from, acts.size())) r.actividadReciente.add(aActividad(a));
        return r;
    }
    @Override public List<Cliente> listarClientes(Sesion sesion) { return config.obtenerClientes().listarClientes(sesion); }
    @Override public Cliente consultarCliente(Sesion sesion, String identificacion) { return config.obtenerClientes().consultar(sesion, identificacion); }
    @Override public void actualizarCliente(Sesion sesion, String identificacion, String nombre, String correo, String telefono) { config.obtenerClientes().actualizarInformacion(sesion, identificacion, nombre, correo, telefono); }
    @Override public void cambiarEstadoCliente(Sesion sesion, String identificacion, EstadoUsuario estado) { config.obtenerClientes().cambiarEstado(sesion, identificacion, estado); }
    @Override public List<Cuenta> cuentasDeCliente(Sesion sesion, String identificacion) { return config.obtenerCuentas().consultarPorCliente(sesion, identificacion); }
    @Override public List<Cuenta> listarCuentas(Sesion sesion) {
        List<Cuenta> todas = new ArrayList<>();
        for (Cliente c : listarClientes(sesion)) todas.addAll(config.obtenerCuentas().consultarPorCliente(sesion, c.obtenerIdentificacion()));
        return todas;
    }
    @Override public Cuenta crearCuenta(Sesion sesion, String identificacionCliente, TipoCuenta tipo) { return config.obtenerCuentas().crear(sesion, identificacionCliente, tipo); }
    @Override public void bloquearCuenta(Sesion sesion, String numero) { config.obtenerCuentas().bloquear(sesion, numero); }
    @Override public void desbloquearCuenta(Sesion sesion, String numero) { config.obtenerCuentas().desbloquear(sesion, numero); }
    @Override public List<Transaccion> listarTransacciones(Sesion sesion) { return config.obtenerTransacciones().listarTodas(sesion); }
    @Override public List<RegistroActividad> listarAuditoria(Sesion sesion) { return config.obtenerAuditoria().listar(sesion, config.obtenerAutorizacion()); }

    private RegistroActividadRespuesta aActividad(RegistroActividad a) {
        RegistroActividadRespuesta r = new RegistroActividadRespuesta();
        r.identificador = a.obtenerIdentificador();
        r.identificacionUsuario = a.obtenerIdentificacionUsuario();
        r.tipoActividad = a.obtenerTipoActividad();
        r.fechaHora = a.obtenerFechaHora() == null ? null : a.obtenerFechaHora().toString();
        r.resultado = a.obtenerResultado();
        r.descripcion = a.obtenerDescripcion();
        r.recursoAfectado = a.obtenerRecursoAfectado();
        return r;
    }
}
