package com.starbank.vista.paneles;

import com.starbank.api.dto.*;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.TareaSesion;
import com.starbank.controlador.gateway.GatewayReporte;
import com.starbank.modelo.enumeraciones.TipoReporte;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

public final class PanelReportes extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayReporte gateway;
    private final SesionControlador sesion;
    private final JComboBox<TipoReporte> reporte = new JComboBox<>(TipoReporte.values());
    private final JTextField desde = new JTextField(10), hasta = new JTextField(10);
    private final JComboBox<String> tipo = new JComboBox<>(), estado = new JComboBox<>();
    private final JButton generar = new BotonPrimario("Generar reporte");
    private final JLabel mensaje = new JLabel("Selecciona el reporte y sus filtros.");
    private final JPanel resumen = new JPanel(new GridLayout(0, 3, 10, 10));
    private final JProgressBar progreso = new JProgressBar();
    private final DefaultTableModel modelo = new DefaultTableModel() {
        @Override public boolean isCellEditable(int fila, int columna) { return false; }
    };
    private boolean ocupada;

    public PanelReportes(GatewayReporte gateway, SesionControlador sesion) {
        this.gateway = gateway; this.sesion = sesion;
        setLayout(new BorderLayout(0, 12)); setBackground(Estilos.FONDO);
        JPanel arriba = new JPanel(); arriba.setOpaque(false); arriba.setLayout(new BoxLayout(arriba, BoxLayout.Y_AXIS));
        arriba.add(new EncabezadoModulo("Reportes administrativos", "Información real para consulta y seguimiento"));
        JPanel linea = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6)); linea.setOpaque(false);
        linea.add(new JLabel("Reporte:")); linea.add(reporte); linea.add(new JLabel("Desde:")); linea.add(desde);
        linea.add(new JLabel("Hasta:")); linea.add(hasta); linea.add(new JLabel("AAAA-MM-DD (opcional)"));
        arriba.add(linea);
        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6)); filtros.setOpaque(false);
        filtros.add(new JLabel("Tipo / actividad:")); filtros.add(tipo);
        filtros.add(new JLabel("Estado / resultado:")); filtros.add(estado); filtros.add(generar);
        arriba.add(filtros);
        JLabel nota = new JLabel("Fechas de registro/creación o del evento. Los saldos de cuentas son actuales.");
        nota.setForeground(Estilos.TEXTO_SECUNDARIO); arriba.add(nota);
        resumen.setOpaque(false); resumen.setBorder(new EmptyBorder(12, 24, 0, 24)); arriba.add(resumen);
        add(arriba, BorderLayout.NORTH);
        JTable tabla = new JTable(modelo); tabla.setRowHeight(30); tabla.setAutoCreateRowSorter(true);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        JPanel centro = new JPanel(new BorderLayout(0, 8)); centro.setOpaque(false); centro.setBorder(new EmptyBorder(0, 24, 20, 24));
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        JPanel pie = new JPanel(new BorderLayout()); pie.setOpaque(false); pie.add(mensaje, BorderLayout.CENTER);
        progreso.setIndeterminate(true); progreso.setVisible(false); progreso.setPreferredSize(new Dimension(110, 8));
        pie.add(progreso, BorderLayout.EAST); centro.add(pie, BorderLayout.SOUTH); add(centro, BorderLayout.CENTER);
        generar.addActionListener(e -> generar());
        reporte.addActionListener(e -> { configurarFiltros(); modelo.setRowCount(0); resumen.removeAll(); resumen.revalidate(); resumen.repaint(); });
        configurarFiltros();
    }

    private void configurarFiltros() {
        TipoReporte seleccionado = (TipoReporte) reporte.getSelectedItem();
        tipo.setEditable(seleccionado == TipoReporte.ACTIVIDAD);
        String[] tipos = switch (seleccionado) {
            case CLIENTES -> new String[]{"Todos"};
            case CUENTAS -> new String[]{"Todos", "AHORROS", "CORRIENTE"};
            case TRANSACCIONES -> new String[]{"Todos", "DEPOSITO", "RETIRO", "TRANSFERENCIA"};
            case ACTIVIDAD -> new String[]{"Todos", "INICIO_SESION", "SOLICITUD_CREADA", "SOLICITUD_RESPUESTA", "SOLICITUD_ESTADO", "REPORTE_GENERADO"};
        };
        String[] estados = switch (seleccionado) {
            case CLIENTES -> new String[]{"Todos", "ACTIVO", "INACTIVO", "BLOQUEADO"};
            case CUENTAS -> new String[]{"Todos", "ACTIVA", "BLOQUEADA", "CERRADA"};
            case TRANSACCIONES -> new String[]{"Todos", "PENDIENTE", "COMPLETADA", "RECHAZADA"};
            case ACTIVIDAD -> new String[]{"Todos", "EXITOSO", "RECHAZADO", "FALLIDO", "ERROR"};
        };
        tipo.setModel(new DefaultComboBoxModel<>(tipos)); estado.setModel(new DefaultComboBoxModel<>(estados));
    }

    @Override public void refrescar() { generar(); }

    private void generar() {
        if (ocupada) return;
        TipoReporte seleccionado = (TipoReporte) reporte.getSelectedItem();
        ReporteFiltros filtros = new ReporteFiltros(desde.getText().strip(), hasta.getText().strip(), filtro(tipo), filtro(estado));
        ocupada = true; habilitar(false); progreso.setVisible(true); mensaje.setText("Generando reporte...");
        TareaSesion.ejecutar(sesion, s -> gateway.generar(s.obtenerIdentificador(), seleccionado, filtros),
                this::mostrar, e -> {
                    modelo.setRowCount(0); resumen.removeAll(); resumen.revalidate(); resumen.repaint();
                    mensaje.setForeground(Estilos.ERROR); mensaje.setText(e.getMessage());
                }, () -> { ocupada = false; habilitar(true); progreso.setVisible(false); });
    }

    private void mostrar(ReporteRespuesta r) {
        modelo.setDataVector(r.filas().stream().map(java.util.List::toArray).toArray(Object[][]::new), r.columnas().toArray());
        resumen.removeAll();
        r.cantidades().forEach((k, v) -> resumen.add(tarjeta(k, String.valueOf(v))));
        r.montos().forEach((k, v) -> resumen.add(tarjeta(k, UtilFormato.moneda(v))));
        resumen.revalidate(); resumen.repaint();
        mensaje.setForeground(Estilos.TEXTO_SECUNDARIO);
        mensaje.setText((r.filas().isEmpty() ? "Sin resultados. " : "Registros: " + r.filas().size() + ". ")
                + "Generado: " + r.generado().replace('T', ' '));
    }

    private JPanel tarjeta(String titulo, String valor) {
        JPanel p = new JPanel(new BorderLayout(0, 6)); p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Estilos.BORDE), new EmptyBorder(10, 12, 10, 12)));
        JLabel t = new JLabel(titulo); t.setFont(Estilos.FUENTE_PEQUENA); t.setForeground(Estilos.TEXTO_SECUNDARIO);
        JLabel v = new JLabel(valor); v.setFont(Estilos.FUENTE_SUBTITULO); p.add(t, BorderLayout.NORTH); p.add(v, BorderLayout.CENTER);
        return p;
    }

    private String filtro(JComboBox<String> campo) {
        Object valor = campo.isEditable() ? campo.getEditor().getItem() : campo.getSelectedItem();
        return valor == null || "Todos".equals(valor) ? null : valor.toString();
    }
    private void habilitar(boolean valor) {
        generar.setEnabled(valor); reporte.setEnabled(valor); desde.setEnabled(valor); hasta.setEnabled(valor);
        tipo.setEnabled(valor); estado.setEnabled(valor);
    }
}
