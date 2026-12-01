package com.starbank.modelo.servicios;

import com.starbank.excepciones.*;
import com.starbank.modelo.entidades.*;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import com.starbank.modelo.repositorios.SolicitudRepositorio;
import com.starbank.modelo.repositorios.UnidadTrabajo;
import com.starbank.utilidades.Validaciones;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

public final class SolicitudServicio {
    private final SolicitudRepositorio solicitudes;
    private final UnidadTrabajo trabajo;
    private final AutorizacionServicio autorizacion;
    private final AuditoriaServicio auditoria;
    private final Clock reloj;

    public SolicitudServicio(SolicitudRepositorio solicitudes, UnidadTrabajo trabajo,
                             AutorizacionServicio autorizacion, AuditoriaServicio auditoria, Clock reloj) {
        this.solicitudes = solicitudes; this.trabajo = trabajo;
        this.autorizacion = autorizacion; this.auditoria = auditoria; this.reloj = reloj;
    }

    public Solicitud crear(String token, String tipo, String descripcion) {
        var cliente = autorizacion.exigirCliente(token);
        return trabajo.ejecutar(() -> {
            var fecha = LocalDateTime.now(reloj);
            var s = new Solicitud(UUID.randomUUID().toString(), cliente.obtenerIdentificacion(), tipo, descripcion,
                    fecha, EstadoSolicitud.REGISTRADA, null,
                    List.of(new SeguimientoSolicitud(fecha, cliente.obtenerIdentificacion(), EstadoSolicitud.REGISTRADA, "")));
            solicitudes.guardar(s);
            auditar(cliente.obtenerIdentificacion(), "SOLICITUD_CREADA", s);
            return s;
        });
    }

    public List<Solicitud> propias(String token) {
        return solicitudes.listar(autorizacion.exigirCliente(token).obtenerIdentificacion());
    }

    public Solicitud propia(String token, String id) {
        var cliente = autorizacion.exigirCliente(token);
        Solicitud s = buscar(id);
        if (!s.identificacionCliente().equals(cliente.obtenerIdentificacion())) {
            auditoria.registrar(cliente.obtenerIdentificacion(), "ACCESO_NO_AUTORIZADO", "RECHAZADO",
                    "Intento de acceso a solicitud ajena.", s.identificador());
            throw new AccesoDenegadoException("No tiene acceso a esta solicitud.");
        }
        return s;
    }

    public List<Solicitud> listar(String token) {
        autorizacion.exigirAdministrador(token);
        return solicitudes.listar(null);
    }

    public Solicitud consultar(String token, String id) {
        autorizacion.exigirAdministrador(token);
        return buscar(id);
    }

    public Solicitud cambiarEstado(String token, String id, EstadoSolicitud estado, int version) {
        return modificar(token, id, version, "SOLICITUD_ESTADO",
                admin -> s -> s.cambiarEstado(estado, admin, LocalDateTime.now(reloj)));
    }

    public Solicitud responder(String token, String id, String respuesta, int version) {
        return modificar(token, id, version, "SOLICITUD_RESPUESTA",
                admin -> s -> s.responder(admin, respuesta, LocalDateTime.now(reloj)));
    }

    private Solicitud modificar(String token, String id, int version, String actividad,
                                Function<String, Function<Solicitud, Solicitud>> cambio) {
        String admin = autorizacion.exigirAdministrador(token).obtenerIdentificacion();
        return trabajo.ejecutar(() -> {
            Solicitud anterior = buscar(id);
            if (anterior.version() != version) throw new RegistroDuplicadoException("La solicitud cambió. Actualice la consulta.");
            if (anterior.administradorAsignado() != null && !anterior.administradorAsignado().equals(admin)) {
                auditoria.registrarIndependiente(admin, "ACCESO_NO_AUTORIZADO", "RECHAZADO", "Solicitud asignada a otro administrador.", id);
                throw new AccesoDenegadoException("La solicitud está asignada a otro administrador.");
            }
            Solicitud nueva = cambio.apply(admin).apply(anterior);
            solicitudes.actualizar(nueva, version);
            auditar(admin, actividad, nueva);
            return nueva;
        });
    }

    private Solicitud buscar(String id) {
        return solicitudes.buscar(Validaciones.texto(id, "El identificador"))
                .orElseThrow(() -> new RegistroNoEncontradoException("La solicitud no existe."));
    }

    private void auditar(String actor, String actividad, Solicitud s) {
        // El texto privado de la solicitud/respuesta se conserva en su historial, no en el registro general.
        auditoria.registrar(actor, actividad, "EXITOSO", "Estado: " + s.estado() + "; versión: " + s.version(), s.identificador());
    }
}
