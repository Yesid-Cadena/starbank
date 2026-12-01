package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.controlador.gateway.GatewayAdminLocal;
import com.starbank.modelo.entidades.RegistroActividad;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.stream.Collectors;

public class PanelAdminAuditoria extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayAdmin admin; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Auditoría", "Consulta de registros de seguridad");
    private final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Fecha y hora","Usuario","Actividad","Resultado","Recurso","Descripción"},0){ public boolean isCellEditable(int r,int c){return false;} };
    private final JTable tabla = new JTable(modelo);
    private final JTextField txtUsuario = new JTextField(10);
    private final JTextField txtDesde = new JTextField(10);
    private final JTextField txtHasta = new JTextField(10);
    private final JTextField txtActividad = new JTextField(10);
    private final JComboBox<String> cbResultado = new JComboBox<>(new String[]{"Todos","EXITOSO","FALLIDO","RECHAZADO","ERROR"});
    private final JLabel msg = new JLabel(" ");
    private List<RegistroActividad> todos = List.of();

    public PanelAdminAuditoria(ConfiguracionServicios config, SesionControlador sesion) { this(new GatewayAdminLocal(config), sesion); }
    public PanelAdminAuditoria(GatewayAdmin admin, SesionControlador sesion) {
        this.admin=admin; this.sesion=sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        tabla.setRowHeight(28); tabla.setFillsViewportHeight(true); tabla.setAutoCreateRowSorter(true);
        tabla.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                String val = v == null ? "" : v.toString();
                if (!sel) comp.setForeground("EXITOSO".equalsIgnoreCase(val) ? Estilos.EXITO : ("FALLIDO".equalsIgnoreCase(val) || "RECHAZADO".equalsIgnoreCase(val) || "ERROR".equalsIgnoreCase(val) ? Estilos.ERROR : Estilos.TEXTO));
                return comp;
            }
        });
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT,6,0)); top.setOpaque(false); top.setBorder(new EmptyBorder(12,24,0,24));
        txtDesde.setToolTipText("AAAA-MM-DD"); txtHasta.setToolTipText("AAAA-MM-DD");
        top.add(new JLabel("Usuario:")); top.add(txtUsuario);
        top.add(new JLabel("Desde:")); top.add(txtDesde); top.add(new JLabel("Hasta:")); top.add(txtHasta);
        top.add(new JLabel("Actividad:")); top.add(txtActividad);
        top.add(new JLabel("Resultado:")); top.add(cbResultado);
        BotonPrimario filtrar = new BotonPrimario("Filtrar"); filtrar.setPreferredSize(new Dimension(100,38)); filtrar.addActionListener(e -> aplicarFiltro());
        top.add(filtrar);
        JPanel centro = new JPanel(new BorderLayout()); centro.setOpaque(false); centro.setBorder(new EmptyBorder(12,24,24,24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); centro.add(msg, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(top, BorderLayout.BEFORE_FIRST_LINE); add(centro, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        msg.setText("Cargando...");
        new SwingWorker<List<RegistroActividad>, Void>() {
            Exception err;
            @Override protected List<RegistroActividad> doInBackground(){ try { return admin.listarAuditoria(sesion.getSesion()); } catch(Exception ex){ err=ex; return List.of(); } }
            @Override protected void done(){
                try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch(Exception ignored){}
                if(err!=null){ if(manejarErrorSesion(err)) return; msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); return; }
                try { todos = get(); aplicarFiltro(); } catch(Exception e){ msg.setForeground(Estilos.ERROR); msg.setText(e.getMessage()); }
            }
        }.execute();
    }

    private void aplicarFiltro() {
        LocalDate desde = parseFecha(txtDesde.getText()); LocalDate hasta = parseFecha(txtHasta.getText());
        String usr = txtUsuario.getText()==null?"":txtUsuario.getText().trim().toLowerCase();
        String act = txtActividad.getText()==null?"":txtActividad.getText().trim().toLowerCase();
        String res = String.valueOf(cbResultado.getSelectedItem());
        if ((txtDesde.getText()!=null && !txtDesde.getText().trim().isEmpty() && desde==null) || (txtHasta.getText()!=null && !txtHasta.getText().trim().isEmpty() && hasta==null)) {
            msg.setForeground(Estilos.ERROR); msg.setText("Formato de fecha inválido. Use AAAA-MM-DD."); return;
        }
        List<RegistroActividad> filtradas = todos.stream().filter(a -> {
            LocalDate f = a.obtenerFechaHora()==null ? null : a.obtenerFechaHora().toLocalDate();
            boolean okD = desde==null || (f!=null && !f.isBefore(desde));
            boolean okH = hasta==null || (f!=null && !f.isAfter(hasta));
            boolean okU = usr.isEmpty() || (a.obtenerIdentificacionUsuario()!=null && a.obtenerIdentificacionUsuario().toLowerCase().contains(usr));
            boolean okA = act.isEmpty() || (a.obtenerTipoActividad()!=null && a.obtenerTipoActividad().toLowerCase().contains(act));
            boolean okR = "Todos".equals(res) || res.equalsIgnoreCase(a.obtenerResultado());
            return okD && okH && okU && okA && okR;
        }).collect(Collectors.toList());
        modelo.setRowCount(0);
        for (RegistroActividad a: filtradas) modelo.addRow(new Object[]{UtilFormato.fecha(a.obtenerFechaHora()), a.obtenerIdentificacionUsuario(), a.obtenerTipoActividad(), a.obtenerResultado(), a.obtenerRecursoAfectado(), a.obtenerDescripcion()});
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); msg.setText("Registros: " + filtradas.size() + " (solo lectura)");
    }

    private LocalDate parseFecha(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try { return LocalDate.parse(s.trim()); } catch (DateTimeParseException e) { return null; }
    }

    private boolean manejarErrorSesion(Exception err) {
        if (err instanceof com.starbank.excepciones.SesionExpiradaException || err instanceof com.starbank.excepciones.SesionInvalidaException) {
            sesion.notificarSesionInvalida(err);
            return true;
        }
        return false;
    }
}
