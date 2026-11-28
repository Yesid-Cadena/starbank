package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

public class PanelAdminTransacciones extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final ConfiguracionServicios config; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Transacciones", "Supervisión de operaciones (solo lectura)");
    private final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Fecha","Tipo","Estado","Monto","Origen","Destino","Descripción","ID"},0){ public boolean isCellEditable(int r,int c){return false;} };
    private final JTable tabla = new JTable(modelo);
    private final JLabel msg = new JLabel(" ");

    public PanelAdminTransacciones(ConfiguracionServicios config, SesionControlador sesion) {
        this.config=config; this.sesion=sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        tabla.setRowHeight(28);
        JPanel centro = new JPanel(new BorderLayout()); centro.setOpaque(false); centro.setBorder(new EmptyBorder(16,24,24,24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); centro.add(msg, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        msg.setText("Cargando...");
        new SwingWorker<List<Transaccion>, Void>() { Exception err; @Override protected List<Transaccion> doInBackground(){ try { return config.obtenerTransacciones().listarTodas(sesion.getSesion()); } catch(Exception ex){ err=ex; return List.of(); } }
            @Override protected void done(){ modelo.setRowCount(0); try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch(Exception ignored){} if(err!=null){ msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); return; } msg.setForeground(Estilos.TEXTO_SECUNDARIO); try{ List<Transaccion> l=get(); msg.setText("Transacciones: "+l.size()); for(Transaccion t:l) modelo.addRow(new Object[]{UtilFormato.fecha(t.obtenerFechaHora()), t.obtenerTipo(), t.obtenerEstado(), UtilFormato.moneda(t.obtenerMonto()), t.obtenerCuentaOrigen(), t.obtenerCuentaDestino(), t.obtenerDescripcion(), t.obtenerIdentificador()}); } catch(Exception e){ msg.setForeground(Estilos.ERROR); msg.setText(e.getMessage()); } }
        }.execute();
    }
}
