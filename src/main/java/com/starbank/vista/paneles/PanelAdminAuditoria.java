package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.modelo.entidades.RegistroActividad;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

public class PanelAdminAuditoria extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final ConfiguracionServicios config; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Auditoría", "Consulta de registros de seguridad");
    private final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Fecha","Usuario","Actividad","Resultado","Recurso","Descripción"},0){ public boolean isCellEditable(int r,int c){return false;} };
    private final JTable tabla = new JTable(modelo);
    private final JLabel msg = new JLabel(" ");

    public PanelAdminAuditoria(ConfiguracionServicios config, SesionControlador sesion) {
        this.config=config; this.sesion=sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        tabla.setRowHeight(28); tabla.setFillsViewportHeight(true);
        JPanel centro = new JPanel(new BorderLayout()); centro.setOpaque(false); centro.setBorder(new EmptyBorder(16,24,24,24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); centro.add(msg, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        msg.setText("Cargando...");
        new SwingWorker<List<RegistroActividad>, Void>() { Exception err; @Override protected List<RegistroActividad> doInBackground(){ try { return config.obtenerAuditoria().listar(sesion.getSesion(), config.obtenerAutorizacion()); } catch(Exception ex){ err=ex; return List.of(); } }
            @Override protected void done(){ modelo.setRowCount(0); try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch(Exception ignored){} if(err!=null){ msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); return; } msg.setForeground(Estilos.TEXTO_SECUNDARIO); msg.setText("Registros: " + getResultSafe().size()); for(RegistroActividad a: getResultSafe()) modelo.addRow(new Object[]{UtilFormato.fecha(a.obtenerFechaHora()), a.obtenerIdentificacionUsuario(), a.obtenerTipoActividad(), a.obtenerResultado(), a.obtenerRecursoAfectado(), a.obtenerDescripcion()}); }
            private List<RegistroActividad> getResultSafe(){ try { return get(); } catch(Exception e){ return List.of(); } }
        }.execute();
    }
}
