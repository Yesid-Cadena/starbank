package com.starbank.modelo.repositorios.memoria;

import com.starbank.excepciones.RegistroDuplicadoException;
import com.starbank.modelo.entidades.Solicitud;
import com.starbank.modelo.repositorios.SolicitudRepositorio;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class SolicitudRepositorioMemoria implements SolicitudRepositorio {
    private final AlmacenMemoria almacen;
    public SolicitudRepositorioMemoria(AlmacenMemoria almacen) { this.almacen = almacen; }

    @Override public void guardar(Solicitud s) {
        almacen.ejecutar(() -> {
            if (almacen.solicitudes().putIfAbsent(s.identificador(), s) != null)
                throw new RegistroDuplicadoException("La solicitud ya existe.");
            return null;
        });
    }

    @Override public void actualizar(Solicitud s, int versionEsperada) {
        almacen.ejecutar(() -> {
            Solicitud anterior = almacen.solicitudes().get(s.identificador());
            if (anterior == null || anterior.version() != versionEsperada)
                throw new RegistroDuplicadoException("La solicitud cambió. Actualice la consulta.");
            almacen.solicitudes().put(s.identificador(), s);
            return null;
        });
    }

    @Override public Optional<Solicitud> buscar(String id) {
        return almacen.ejecutar(() -> Optional.ofNullable(almacen.solicitudes().get(id)));
    }

    @Override public List<Solicitud> listar(String cliente) {
        return almacen.ejecutar(() -> almacen.solicitudes().values().stream()
                .filter(s -> cliente == null || s.identificacionCliente().equals(cliente))
                .sorted(Comparator.comparing(Solicitud::fecha).thenComparing(Solicitud::identificador).reversed()).toList());
    }
}
