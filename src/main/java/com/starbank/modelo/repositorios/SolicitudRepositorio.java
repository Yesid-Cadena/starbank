package com.starbank.modelo.repositorios;

import com.starbank.modelo.entidades.Solicitud;
import java.util.List;
import java.util.Optional;

public interface SolicitudRepositorio {
    void guardar(Solicitud solicitud);
    void actualizar(Solicitud solicitud, int versionEsperada);
    Optional<Solicitud> buscar(String identificador);
    /** null solo para consultas administrativas, autorizadas por el servicio. */
    List<Solicitud> listar(String identificacionCliente);
}
