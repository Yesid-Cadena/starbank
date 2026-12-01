package com.starbank.vista.paneles;

import com.starbank.api.dto.SolicitudRespuesta;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.TareaSesion;
import com.starbank.controlador.gateway.GatewaySolicitud;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/** Misma vista MVC y gateway para atención local y remota. */
public final class PanelSolicitudes extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewaySolicitud gateway;
    private final SesionControlador sesion;
    private final boolean admin;
    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Identificador", "Cliente", "Tipo", "Fecha", "Estado", "Asignada a"}, 0) {
        @Override public boolean isCellEditable(int fila, int columna) { return false; }
    };
    private final JTable tabla = new JTable(modelo);
    private final JTextField buscar = new JTextField(18);
    private final JComboBox<String> estado = new JComboBox<>(new String[]{"Todos", "REGISTRADA", "EN_ATENCION", "RESUELTA"});
    private final JLabel mensaje = new JLabel("Sin solicitudes cargadas.");
    private final JProgressBar progreso = new JProgressBar();
    private final List<JButton> acciones = new ArrayList<>();
    private List<SolicitudRespuesta> solicitudes = List.of();
    private boolean ocupada;

    public PanelSolicitudes(GatewaySolicitud gateway, SesionControlador sesion, boolean admin) {
        this.gateway = gateway; this.sesion = sesion; this.admin = admin;
        setLayout(new BorderLayout(0, 12)); setBackground(Estilos.FONDO);
        JPanel arriba = new JPanel(); arriba.setOpaque(false); arriba.setLayout(new BoxLayout(arriba, BoxLayout.Y_AXIS));
        arriba.add(new EncabezadoModulo(admin ? "Solicitudes" : "Atención al cliente",
                admin ? "Consulta, atención y seguimiento de solicitudes" : "Registra tu solicitud y consulta las respuestas"));
        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6)); filtros.setOpaque(false);
        filtros.add(new JLabel("Buscar:")); filtros.add(buscar);
        filtros.add(new JLabel("Estado:")); filtros.add(estado);
        filtros.add(boton("Filtrar", this::filtrar)); filtros.add(boton("Actualizar", this::refrescar));
        arriba.add(filtros);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6)); botones.setOpaque(false);
        if (!admin) botones.add(boton("Nueva solicitud", this::crear));
        botones.add(boton("Ver detalle e historial", this::detalle));
        if (admin) {
            botones.add(boton("Tomar solicitud", () -> cambiar(EstadoSolicitud.EN_ATENCION)));
            botones.add(boton("Responder", this::responder));
            botones.add(boton("Resolver", () -> cambiar(EstadoSolicitud.RESUELTA)));
        }
        arriba.add(botones); add(arriba, BorderLayout.NORTH);
        tabla.setRowHeight(30); tabla.setAutoCreateRowSorter(true); tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel centro = new JPanel(new BorderLayout(0, 8)); centro.setOpaque(false); centro.setBorder(new EmptyBorder(0, 24, 20, 24));
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        JPanel pie = new JPanel(new BorderLayout(8, 0)); pie.setOpaque(false);
        progreso.setIndeterminate(true); progreso.setVisible(false); progreso.setPreferredSize(new Dimension(110, 8));
        pie.add(mensaje, BorderLayout.CENTER); pie.add(progreso, BorderLayout.EAST); centro.add(pie, BorderLayout.SOUTH);
        add(centro, BorderLayout.CENTER);
        buscar.addActionListener(e -> filtrar()); estado.addActionListener(e -> filtrar());
    }

    private JButton boton(String texto, Runnable accion) {
        JButton b = new BotonSecundario(texto);
        b.addActionListener(e -> accion.run()); acciones.add(b); return b;
    }

    @Override public void refrescar() {
        ejecutar(s -> admin ? gateway.listar(s.obtenerIdentificador()) : gateway.propias(s.obtenerIdentificador()),
                lista -> { solicitudes = lista; filtrar(); });
    }

    private void filtrar() {
        String q = buscar.getText().strip().toLowerCase(Locale.ROOT);
        String est = (String) estado.getSelectedItem();
        modelo.setRowCount(0);
        for (var s : solicitudes) {
            String texto = s.identificador() + " " + s.identificacionCliente() + " " + s.tipo() + " " + s.descripcion();
            if (texto.toLowerCase(Locale.ROOT).contains(q) && ("Todos".equals(est) || s.estado().equals(est)))
                modelo.addRow(new Object[]{s.identificador(), s.identificacionCliente(), s.tipo(),
                        s.fecha().replace('T', ' '), s.estado(), s.administradorAsignado() == null ? "Sin asignar" : s.administradorAsignado()});
        }
        mensaje.setForeground(Estilos.TEXTO_SECUNDARIO);
        mensaje.setText(modelo.getRowCount() == 0 ? "No hay solicitudes para estos filtros." : "Solicitudes: " + modelo.getRowCount());
    }

    private SolicitudRespuesta seleccionada() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { mensaje.setText("Selecciona una solicitud."); return null; }
        String id = modelo.getValueAt(tabla.convertRowIndexToModel(fila), 0).toString();
        return solicitudes.stream().filter(s -> s.identificador().equals(id)).findFirst().orElse(null);
    }

    private void crear() {
        JTextField tipo = new JTextField(28); JTextArea descripcion = texto("", true);
        int opcion = JOptionPane.showConfirmDialog(this,
                new Object[]{"Tipo de solicitud (descripción breve):", tipo, "Descripción:", new JScrollPane(descripcion)},
                "Nueva solicitud", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opcion != JOptionPane.OK_OPTION) return;
        String t = tipo.getText(), d = descripcion.getText();
        ejecutar(s -> gateway.crear(s.obtenerIdentificador(), t, d), r -> refrescar());
    }

    private void detalle() {
        var seleccion = seleccionada(); if (seleccion == null) return;
        ejecutar(s -> admin ? gateway.consultar(s.obtenerIdentificador(), seleccion.identificador())
                        : gateway.propia(s.obtenerIdentificador(), seleccion.identificador()),
                r -> {
                    StringBuilder contenido = new StringBuilder("Solicitud: ").append(r.identificador())
                            .append("\nCliente: ").append(r.identificacionCliente()).append("\nTipo: ").append(r.tipo())
                            .append("\nEstado: ").append(r.estado()).append("\n\n").append(r.descripcion()).append("\n\nHistorial:\n");
                    for (var h : r.historial()) contenido.append(h.fecha().replace('T', ' ')).append(" | ")
                            .append(h.estado()).append(" | ").append(h.actor()).append("\n")
                            .append(h.respuesta().isBlank() ? "Cambio de estado" : h.respuesta()).append("\n\n");
                    JTextArea area = texto(contenido.toString(), false); area.setRows(18); area.setColumns(50); area.setCaretPosition(0);
                    JOptionPane.showMessageDialog(this, new JScrollPane(area), "Detalle de solicitud", JOptionPane.PLAIN_MESSAGE);
                });
    }

    private void responder() {
        var seleccion = seleccionada(); if (seleccion == null) return;
        JTextArea respuesta = texto("", true);
        int opcion = JOptionPane.showConfirmDialog(this, new JScrollPane(respuesta), "Registrar respuesta",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opcion != JOptionPane.OK_OPTION) return;
        String contenido = respuesta.getText();
        ejecutar(s -> gateway.responder(s.obtenerIdentificador(), seleccion.identificador(), contenido, seleccion.version()), r -> refrescar());
    }

    private void cambiar(EstadoSolicitud nuevo) {
        var seleccion = seleccionada(); if (seleccion == null) return;
        if (JOptionPane.showConfirmDialog(this, "¿Cambiar la solicitud a " + nuevo + "?", "Confirmar",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        ejecutar(s -> gateway.cambiarEstado(s.obtenerIdentificador(), seleccion.identificador(), nuevo, seleccion.version()), r -> refrescar());
    }

    private JTextArea texto(String contenido, boolean editable) {
        JTextArea t = new JTextArea(contenido, 7, 36);
        t.setEditable(editable); t.setLineWrap(true); t.setWrapStyleWord(true); t.setFont(Estilos.FUENTE_NORMAL); return t;
    }

    private <T> void ejecutar(Function<Sesion, T> operacion, Consumer<T> resultado) {
        if (ocupada) return;
        ocupada = true; acciones.forEach(b -> b.setEnabled(false)); progreso.setVisible(true); mensaje.setText("Cargando...");
        TareaSesion.ejecutar(sesion, operacion, resultado, e -> {
            mensaje.setForeground(Estilos.ERROR); mensaje.setText(e.getMessage());
        }, () -> { ocupada = false; acciones.forEach(b -> b.setEnabled(true)); progreso.setVisible(false); });
    }
}
