package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.controlador.gateway.GatewayAdminLocal;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.stream.Collectors;

public class PanelAdminTransacciones extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayAdmin admin; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Transacciones", "Supervisión de operaciones (solo lectura)");
    private final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Fecha y hora","Tipo","Cuenta origen","Cuenta destino","Monto","Estado","Descripción","ID"},0){ public boolean isCellEditable(int r,int c){return false;} };
    private final JTable tabla = new JTable(modelo);
    private final JTextField txtDesde = new JTextField(10);
    private final JTextField txtHasta = new JTextField(10);
    private final JComboBox<String> cbTipo = new JComboBox<>(new String[]{"Todos","DEPOSITO","RETIRO","TRANSFERENCIA"});
    private final JComboBox<String> cbEstado = new JComboBox<>(new String[]{"Todos","EXITOSA","RECHAZADA"});
    private final JLabel msg = new JLabel(" ");
    private List<Transaccion> todas = List.of();

    public PanelAdminTransacciones(ConfiguracionServicios config, SesionControlador sesion) { this(new GatewayAdminLocal(config), sesion); }
    public PanelAdminTransacciones(GatewayAdmin admin, SesionControlador sesion) {
        this.admin=admin; this.sesion=sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        tabla.setRowHeight(28); tabla.setAutoCreateRowSorter(true);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0)); top.setOpaque(false); top.setBorder(new EmptyBorder(12,24,0,24));
        txtDesde.setToolTipText("AAAA-MM-DD"); txtHasta.setToolTipText("AAAA-MM-DD");
        top.add(new JLabel("Desde:")); top.add(txtDesde); top.add(new JLabel("Hasta:")); top.add(txtHasta);
        top.add(new JLabel("Tipo:")); top.add(cbTipo); top.add(new JLabel("Estado:")); top.add(cbEstado);
        BotonPrimario filtrar = new BotonPrimario("Filtrar"); filtrar.setPreferredSize(new Dimension(110,38)); filtrar.addActionListener(e -> aplicarFiltro());
        BotonSecundario detalle = new BotonSecundario("Ver detalle"); detalle.addActionListener(e -> verDetalle());
        top.add(filtrar); top.add(detalle);
        JPanel centro = new JPanel(new BorderLayout()); centro.setOpaque(false); centro.setBorder(new EmptyBorder(12,24,24,24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); centro.add(msg, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(top, BorderLayout.BEFORE_FIRST_LINE); add(centro, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        msg.setText("Cargando...");
        new SwingWorker<List<Transaccion>, Void>() {
            Exception err;
            @Override protected List<Transaccion> doInBackground(){ try { return admin.listarTransacciones(sesion.getSesion()); } catch(Exception ex){ err=ex; return List.of(); } }
            @Override protected void done(){
                try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch(Exception ignored){}
                if(err!=null){ if(manejarErrorSesion(err)) return; msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); return; }
                try { todas = get(); aplicarFiltro(); } catch(Exception e){ msg.setForeground(Estilos.ERROR); msg.setText(e.getMessage()); }
            }
        }.execute();
    }

    private void aplicarFiltro() {
        LocalDate desde = parseFecha(txtDesde.getText()); LocalDate hasta = parseFecha(txtHasta.getText());
        String tipo = String.valueOf(cbTipo.getSelectedItem()); String est = String.valueOf(cbEstado.getSelectedItem());
        if ((txtDesde.getText()!=null && !txtDesde.getText().trim().isEmpty() && desde==null) || (txtHasta.getText()!=null && !txtHasta.getText().trim().isEmpty() && hasta==null)) {
            msg.setForeground(Estilos.ERROR); msg.setText("Formato de fecha inválido. Use AAAA-MM-DD."); return;
        }
        List<Transaccion> filtradas = todas.stream().filter(t -> {
            LocalDate f = t.obtenerFechaHora()==null ? null : t.obtenerFechaHora().toLocalDate();
            boolean okD = desde==null || (f!=null && !f.isBefore(desde));
            boolean okH = hasta==null || (f!=null && !f.isAfter(hasta));
            boolean okT = "Todos".equals(tipo) || t.obtenerTipo().name().equals(tipo);
            boolean okE = "Todos".equals(est) || t.obtenerEstado().name().equals(est);
            return okD && okH && okT && okE;
        }).collect(Collectors.toList());
        modelo.setRowCount(0);
        for (Transaccion t: filtradas) modelo.addRow(new Object[]{UtilFormato.fecha(t.obtenerFechaHora()), t.obtenerTipo(), t.obtenerCuentaOrigen(), t.obtenerCuentaDestino(), UtilFormato.moneda(t.obtenerMonto()), t.obtenerEstado(), t.obtenerDescripcion(), t.obtenerIdentificador()});
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); msg.setText("Transacciones: " + filtradas.size() + " (solo lectura)");
    }

    private LocalDate parseFecha(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try { return LocalDate.parse(s.trim()); } catch (DateTimeParseException e) { return null; }
    }

    private void verDetalle() {
        int r = tabla.getSelectedRow(); if (r < 0) { msg.setForeground(Estilos.ADVERTENCIA); msg.setText("Selecciona una transacción."); return; }
        int m = tabla.convertRowIndexToModel(r);
        StringBuilder sb = new StringBuilder();
        for (int i=0; i<modelo.getColumnCount(); i++) sb.append(modelo.getColumnName(i)).append(": ").append(modelo.getValueAt(m,i)).append("\n");
        JTextArea area = new JTextArea(sb.toString(), 10, 45); area.setEditable(false); area.setLineWrap(true); area.setWrapStyleWord(true);
        JOptionPane.showMessageDialog(this, new JScrollPane(area), "Detalle de transacción", JOptionPane.INFORMATION_MESSAGE);
    }

    private boolean manejarErrorSesion(Exception err) {
        if (err instanceof com.starbank.excepciones.SesionExpiradaException || err instanceof com.starbank.excepciones.SesionInvalidaException) {
            sesion.notificarSesionInvalida(err);
            return true;
        }
        return false;
    }
}
