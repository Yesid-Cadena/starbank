package com.starbank.modelo.repositorios.jdbc;

import com.starbank.excepciones.PersistenciaException;
import com.starbank.excepciones.RegistroDuplicadoException;
import com.starbank.modelo.entidades.SeguimientoSolicitud;
import com.starbank.modelo.entidades.Solicitud;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import com.starbank.modelo.repositorios.SolicitudRepositorio;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class SolicitudRepositorioJdbc implements SolicitudRepositorio {
    private final UnidadTrabajoJdbc trabajo;
    public SolicitudRepositorioJdbc(UnidadTrabajoJdbc trabajo) { this.trabajo = trabajo; }

    @Override public void guardar(Solicitud s) {
        trabajo.ejecutar(() -> {
            try (PreparedStatement ps = trabajo.obtenerConexion().prepareStatement(
                    "INSERT INTO solicitudes(identificador,identificacion_cliente,tipo,descripcion,fecha,estado,administrador_asignado,version) VALUES(?,?,?,?,?,?,?,?)")) {
                ps.setString(1, s.identificador()); ps.setString(2, s.identificacionCliente());
                ps.setString(3, s.tipo()); ps.setString(4, s.descripcion());
                ps.setTimestamp(5, Timestamp.valueOf(s.fecha())); ps.setString(6, s.estado().name());
                ps.setString(7, s.administradorAsignado()); ps.setInt(8, s.version());
                ps.executeUpdate();
                insertarSeguimiento(s);
                return null;
            } catch (SQLException e) { throw new PersistenciaException("No se pudo guardar la solicitud.", e); }
        });
    }

    @Override public void actualizar(Solicitud s, int versionEsperada) {
        trabajo.ejecutar(() -> {
            try (PreparedStatement ps = trabajo.obtenerConexion().prepareStatement(
                    "UPDATE solicitudes SET estado=?,administrador_asignado=?,version=? WHERE identificador=? AND version=?")) {
                ps.setString(1, s.estado().name()); ps.setString(2, s.administradorAsignado());
                ps.setInt(3, s.version()); ps.setString(4, s.identificador()); ps.setInt(5, versionEsperada);
                if (ps.executeUpdate() != 1) throw new RegistroDuplicadoException("La solicitud cambió. Actualice la consulta.");
                insertarSeguimiento(s);
                return null;
            } catch (SQLException e) { throw new PersistenciaException("No se pudo actualizar la solicitud.", e); }
        });
    }

    private void insertarSeguimiento(Solicitud s) throws SQLException {
        SeguimientoSolicitud h = s.historial().getLast();
        try (PreparedStatement ps = trabajo.obtenerConexion().prepareStatement(
                "INSERT INTO solicitudes_historial(solicitud_id,version,fecha,actor,estado,respuesta) VALUES(?,?,?,?,?,?)")) {
            ps.setString(1, s.identificador()); ps.setInt(2, s.version());
            ps.setTimestamp(3, Timestamp.valueOf(h.fecha())); ps.setString(4, h.actor());
            ps.setString(5, h.estado().name()); ps.setString(6, h.respuesta()); ps.executeUpdate();
        }
    }

    @Override public Optional<Solicitud> buscar(String id) {
        return consultar("WHERE identificador=?", id).stream().findFirst();
    }

    @Override public List<Solicitud> listar(String cliente) {
        return consultar(cliente == null ? "" : "WHERE identificacion_cliente=?", cliente);
    }

    private List<Solicitud> consultar(String condicion, String valor) {
        return trabajo.ejecutar(() -> {
            try (PreparedStatement ps = trabajo.obtenerConexion().prepareStatement(
                    "SELECT * FROM solicitudes " + condicion + " ORDER BY fecha DESC,identificador DESC")) {
                if (valor != null) ps.setString(1, valor);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Solicitud> lista = new ArrayList<>();
                    while (rs.next()) {
                        String id = rs.getString("identificador");
                        // La versión limita el historial al mismo estado leído, incluso con escrituras concurrentes.
                        lista.add(new Solicitud(id, rs.getString("identificacion_cliente"), rs.getString("tipo"),
                                rs.getString("descripcion"), rs.getTimestamp("fecha").toLocalDateTime(),
                                EstadoSolicitud.valueOf(rs.getString("estado")), rs.getString("administrador_asignado"),
                                historial(id, rs.getInt("version"))));
                    }
                    return lista;
                }
            } catch (SQLException e) { throw new PersistenciaException("No se pudieron consultar las solicitudes.", e); }
        });
    }

    private List<SeguimientoSolicitud> historial(String id, int version) throws SQLException {
        try (PreparedStatement ps = trabajo.obtenerConexion().prepareStatement(
                "SELECT * FROM solicitudes_historial WHERE solicitud_id=? AND version<=? ORDER BY version")) {
            ps.setString(1, id); ps.setInt(2, version);
            try (ResultSet rs = ps.executeQuery()) {
                List<SeguimientoSolicitud> lista = new ArrayList<>();
                while (rs.next()) lista.add(new SeguimientoSolicitud(rs.getTimestamp("fecha").toLocalDateTime(),
                        rs.getString("actor"), EstadoSolicitud.valueOf(rs.getString("estado")), rs.getString("respuesta")));
                return lista;
            }
        }
    }
}
