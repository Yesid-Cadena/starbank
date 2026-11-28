package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.modelo.entidades.Cliente;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class PanelAdminCuentas extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final ConfiguracionServicios config; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Cuentas", "Gestión administrativa de cuentas");
    private final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Número","Cliente","Tipo","Estado","Saldo"},0){ public boolean isCellEditable(int r,int c){return false;} };
    private final JTable tabla = new JTable(modelo);
    private final JLabel msg = new JLabel(" ");

    public PanelAdminCuentas(ConfiguracionServicios config, SesionControlador sesion) {
        this.config=config; this.sesion=sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        tabla.setRowHeight(28);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT,10,0)); top.setOpaque(false); top.setBorder(new EmptyBorder(12,24,0,24));
        BotonPrimario refrescar = new BotonPrimario("Refrescar"); refrescar.setPreferredSize(new Dimension(130,40)); refrescar.addActionListener(e -> refrescar());
        BotonSecundario crear = new BotonSecundario("Crear cuenta"); crear.addActionListener(e -> crearCuenta());
        BotonSecundario bloquear = new BotonSecundario("Bloquear"); bloquear.addActionListener(e -> cambiarBloqueo(true));
        BotonSecundario desbloquear = new BotonSecundario("Desbloquear"); desbloquear.addActionListener(e -> cambiarBloqueo(false));
        top.add(refrescar); top.add(crear); top.add(bloquear); top.add(desbloquear);
        JPanel centro = new JPanel(new BorderLayout()); centro.setOpaque(false); centro.setBorder(new EmptyBorder(12,24,24,24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); centro.add(msg, BorderLayout.NORTH); centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(top, BorderLayout.BEFORE_FIRST_LINE); add(centro, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        msg.setText("Cargando...");
        new SwingWorker<List<Cuenta>, Void>() { Exception err; @Override protected List<Cuenta> doInBackground(){ try { var s=sesion.getSesion(); List<Cliente> clientes=config.obtenerClientes().listarClientes(s); List<Cuenta> todas=new ArrayList<>(); for(Cliente c:clientes) todas.addAll(config.obtenerCuentas().consultarPorCliente(s,c.obtenerIdentificacion())); return todas; } catch(Exception ex){ err=ex; return List.of(); } }
            @Override protected void done(){ modelo.setRowCount(0); try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch(Exception ignored){} if(err!=null){ msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); return; } try{ List<Cuenta> l=get(); msg.setForeground(Estilos.TEXTO_SECUNDARIO); msg.setText("Cuentas: "+l.size()); for(Cuenta c:l) modelo.addRow(new Object[]{c.obtenerNumeroCuenta(), c.obtenerCliente().obtenerIdentificacion()+" - "+c.obtenerCliente().obtenerNombre(), c.obtenerTipoCuenta(), c.obtenerEstado(), UtilFormato.moneda(c.consultarSaldo())}); }catch(Exception e){ msg.setForeground(Estilos.ERROR); msg.setText(e.getMessage()); } }
        }.execute();
    }

    private String numeroSeleccionado() { int r=tabla.getSelectedRow(); return r<0?null:String.valueOf(modelo.getValueAt(r,0)); }

    private void crearCuenta() {
        JTextField id = new JTextField(); JComboBox<TipoCuenta> tipo = new JComboBox<>(TipoCuenta.values());
        Object[] msgObj = {"Identificación del cliente:", id, "Tipo de cuenta:", tipo};
        int op = JOptionPane.showConfirmDialog(this, msgObj, "Crear cuenta", JOptionPane.OK_CANCEL_OPTION);
        if (op != JOptionPane.OK_OPTION) return;
        new SwingWorker<Void,Void>() { Exception err; @Override protected Void doInBackground(){ try { config.obtenerCuentas().crear(sesion.getSesion(), id.getText().trim(), (TipoCuenta) tipo.getSelectedItem()); } catch(Exception ex){ err=ex; } return null; }
            @Override protected void done(){ if(err!=null){ JOptionPane.showMessageDialog(PanelAdminCuentas.this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE); } else { refrescar(); } }
        }.execute();
    }

    private void cambiarBloqueo(boolean bloquear) {
        String num = numeroSeleccionado(); if (num==null) { msg.setForeground(Estilos.ADVERTENCIA); msg.setText("Selecciona una cuenta."); return; }
        int conf = JOptionPane.showConfirmDialog(this, (bloquear?"¿Bloquear":"¿Desbloquear") + " la cuenta " + num + "?", "Confirmar", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;
        new SwingWorker<Void,Void>() { Exception err; @Override protected Void doInBackground(){ try { if(bloquear) config.obtenerCuentas().bloquear(sesion.getSesion(), num); else config.obtenerCuentas().desbloquear(sesion.getSesion(), num); } catch(Exception ex){ err=ex; } return null; }
            @Override protected void done(){ if(err!=null){ msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); } else { msg.setForeground(Estilos.EXITO); msg.setText("Cuenta actualizada."); refrescar(); } }
        }.execute();
    }
}
