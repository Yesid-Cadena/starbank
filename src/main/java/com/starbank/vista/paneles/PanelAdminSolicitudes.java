package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.controlador.gateway.GatewayAdminLocal;
import com.starbank.excepciones.SesionExpiradaException;
import com.starbank.excepciones.SesionInvalidaException;
import com.starbank.modelo.entidades.Cliente;
import com.starbank.modelo.enumeraciones.EstadoUsuario;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.stream.Collectors;

public class PanelAdminSolicitudes extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayAdmin admin;
    private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Solicitudes", "Revisión de usuarios inactivos o bloqueados");
    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Identificación", "Nombre", "Correo", "Teléfono", "Estado actual"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable tabla = new JTable(modelo);
    private final JLabel msg = new JLabel(" ");

    public PanelAdminSolicitudes(ConfiguracionServicios config, SesionControlador sesion) {
        this(new GatewayAdminLocal(config), sesion);
    }

    public PanelAdminSolicitudes(GatewayAdmin admin, SesionControlador sesion) {
        this.admin = admin;
        this.sesion = sesion;
        setLayout(new BorderLayout());
        setBackground(Estilos.FONDO);
        add(encabezado, BorderLayout.NORTH);

        tabla.setRowHeight(28);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(12, 24, 0, 24));

        BotonPrimario refrescar = new BotonPrimario("Refrescar");
        refrescar.setPreferredSize(new Dimension(130, 40));
        refrescar.addActionListener(e -> refrescar());

        BotonSecundario aprobar = new BotonSecundario("Aprobar / Activar");
        aprobar.addActionListener(e -> aprobarSeleccionado());

        top.add(refrescar);
        top.add(aprobar);

        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.setBorder(new EmptyBorder(12, 24, 24, 24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO);
        centro.add(msg, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);

        add(top, BorderLayout.BEFORE_FIRST_LINE);
        add(centro, BorderLayout.CENTER);
    }

    @Override
    public void refrescar() {
        msg.setText("Cargando...");
        new SwingWorker<List<Cliente>, Void>() {
            Exception err;

            @Override
            protected List<Cliente> doInBackground() {
                try {
                    return admin.listarClientes(sesion.getSesion()).stream()
                            .filter(c -> c.obtenerEstado() != EstadoUsuario.ACTIVO)
                            .collect(Collectors.toList());
                } catch (Exception ex) {
                    err = ex;
                    return List.of();
                }
            }

            @Override
            protected void done() {
                modelo.setRowCount(0);
                try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch (Exception ignored) {}
                if (err != null) {
                    if (manejarErrorSesion(err)) return;
                    msg.setForeground(Estilos.ERROR);
                    msg.setText(err.getMessage());
                    return;
                }
                try {
                    List<Cliente> pendientes = get();
                    msg.setForeground(Estilos.TEXTO_SECUNDARIO);
                    msg.setText("Solicitudes / usuarios pendientes por activar: " + pendientes.size());
                    for (Cliente c : pendientes) {
                        modelo.addRow(new Object[]{
                                c.obtenerIdentificacion(), c.obtenerNombre(),
                                c.obtenerCorreo(), c.obtenerTelefono(), c.obtenerEstado()
                        });
                    }
                } catch (Exception e) {
                    msg.setForeground(Estilos.ERROR);
                    msg.setText(e.getMessage());
                }
            }
        }.execute();
    }

    private void aprobarSeleccionado() {
        int r = tabla.getSelectedRow();
        if (r < 0) {
            msg.setForeground(Estilos.ADVERTENCIA);
            msg.setText("Selecciona un usuario de la tabla.");
            return;
        }
        String id = String.valueOf(modelo.getValueAt(r, 0));
        new SwingWorker<Void, Void>() {
            Exception err;

            @Override
            protected Void doInBackground() {
                try {
                    admin.cambiarEstadoCliente(sesion.getSesion(), id, EstadoUsuario.ACTIVO);
                } catch (Exception ex) {
                    err = ex;
                }
                return null;
            }

            @Override
            protected void done() {
                if (err != null) {
                    if (manejarErrorSesion(err)) return;
                    msg.setForeground(Estilos.ERROR);
                    msg.setText(err.getMessage());
                } else {
                    msg.setForeground(Estilos.EXITO);
                    msg.setText("Usuario " + id + " activado correctamente.");
                    refrescar();
                }
            }
        }.execute();
    }

    private boolean manejarErrorSesion(Exception err) {
        if (err instanceof SesionExpiradaException || err instanceof SesionInvalidaException) {
            sesion.notificarSesionInvalida(err);
            return true;
        }
        return false;
    }
}