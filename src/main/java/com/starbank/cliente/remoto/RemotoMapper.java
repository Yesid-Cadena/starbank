package com.starbank.cliente.remoto;

import com.starbank.api.dto.*;
import com.starbank.excepciones.PersistenciaException;
import com.starbank.modelo.entidades.*;
import com.starbank.modelo.enumeraciones.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

final class RemotoMapper {
    private RemotoMapper() {}

    static Cliente aCliente(UsuarioRespuesta ur) {
        if (ur == null) throw new PersistenciaException("Respuesta inválida del servidor.");
        return new Cliente(ur.identificacion, ur.nombre, ur.correo, ur.telefono,
                ClaveProtegida.reconstruir(new byte[16], new byte[32], 1),
                LocalDateTime.now(), EstadoUsuario.valueOf(ur.estado));
    }

    static Cuenta aCuenta(CuentaRespuesta cr) {
        if (cr == null) throw new PersistenciaException("Respuesta inválida del servidor.");
        Cliente titular = new Cliente(
                cr.identificacionCliente == null ? "REMOTO" : cr.identificacionCliente,
                cr.nombreCliente == null ? "Titular" : cr.nombreCliente,
                "remoto@starbank.local", "0000000000",
                ClaveProtegida.reconstruir(new byte[16], new byte[32], 1),
                LocalDateTime.now(), EstadoUsuario.ACTIVO);
        LocalDateTime fecha = cr.fechaCreacion == null ? LocalDateTime.now() : LocalDateTime.parse(cr.fechaCreacion);
        BigDecimal saldo = cr.saldo == null ? BigDecimal.ZERO : new BigDecimal(cr.saldo);
        return new Cuenta(cr.numero, TipoCuenta.valueOf(cr.tipo), titular, fecha, saldo, EstadoCuenta.valueOf(cr.estado));
    }

    static List<Cuenta> aCuentas(List<CuentaRespuesta> lista) {
        return lista == null ? List.of() : lista.stream().map(RemotoMapper::aCuenta).toList();
    }

    static Transaccion aTransaccion(TransaccionRespuesta tr) {
        if (tr == null) throw new PersistenciaException("Respuesta inválida del servidor.");
        TipoTransaccion tipo = TipoTransaccion.valueOf(tr.tipo);
        BigDecimal monto = new BigDecimal(tr.monto);
        LocalDateTime fecha = LocalDateTime.parse(tr.fechaHora);
        EstadoTransaccion estado = EstadoTransaccion.valueOf(tr.estado);
        if (tipo == TipoTransaccion.TRANSFERENCIA) {
            return new Transferencia(tr.identificador, monto, fecha, tr.cuentaOrigen, tr.cuentaDestino, estado, tr.descripcion);
        }
        return new Transaccion(tr.identificador, tipo, monto, fecha, tr.cuentaOrigen, tr.cuentaDestino, estado, tr.descripcion);
    }

    static List<Transaccion> aTransacciones(List<TransaccionRespuesta> lista) {
        return lista == null ? List.of() : lista.stream().map(RemotoMapper::aTransaccion).toList();
    }
}
