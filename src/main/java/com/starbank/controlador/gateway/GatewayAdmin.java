package com.starbank.controlador.gateway;

import com.starbank.api.dto.ResumenAdminRespuesta;
import com.starbank.modelo.entidades.*;
import com.starbank.modelo.enumeraciones.EstadoUsuario;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import java.util.List;

public interface GatewayAdmin {
    ResumenAdminRespuesta resumen(Sesion sesion);
    List<Cliente> listarClientes(Sesion sesion);
    Cliente consultarCliente(Sesion sesion, String identificacion);
    void actualizarCliente(Sesion sesion, String identificacion, String nombre, String correo, String telefono);
    void cambiarEstadoCliente(Sesion sesion, String identificacion, EstadoUsuario estado);
    List<Cuenta> cuentasDeCliente(Sesion sesion, String identificacion);
    List<Cuenta> listarCuentas(Sesion sesion);
    Cuenta crearCuenta(Sesion sesion, String identificacionCliente, TipoCuenta tipo);
    void bloquearCuenta(Sesion sesion, String numero);
    void desbloquearCuenta(Sesion sesion, String numero);
    List<Transaccion> listarTransacciones(Sesion sesion);
    List<RegistroActividad> listarAuditoria(Sesion sesion);
}
