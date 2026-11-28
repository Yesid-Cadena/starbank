package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.modelo.entidades.Cliente;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.enumeraciones.EstadoUsuario;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

public class PanelAdminClientes extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final ConfiguracionServicios config; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Clientes", "Gestión administrativa de clientes");
    private final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Identificación","Nombre","Correo","Teléfono","Estado"},0){ public boolean isCellEditable(int r,int c){return false;} };
    private final JTable tabla = new JTable(modelo);
    private final JLabel msg = new JLabel(" ");

    public PanelAdminClientes(ConfiguracionServicios config, SesionControlador sesion) {
        this.config=config; this.sesion=sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        tabla.setRowHeight(28);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT,10,0)); top.setOpaque(false); top.setBorder(new EmptyBorder(12,24,0,24));
        BotonPrimario refrescar = new BotonPrimario("Refrescar"); refrescar.setPreferredSize(new Dimension(130,40)); refrescar.addActionListener(e -> refrescar());
        BotonSecundario ver = new BotonSecundario("Ver detalle"); ver.addActionListener(e -> verDetalle());
        BotonSecundario activar = new BotonSecundario("Activar"); activar.addActionListener(e -> cambiarEstado(EstadoUsuario.ACTIVO));
        JButton desactivar = new JButton("Desactivar/Bloquear"); desactivar.addActionListener(e -> cambiarEstado(EstadoUsuario.BLOQUEADO));
        top.add(refrescar); top.add(ver); top.add(activar); top.add(desactivar);
        JPanel centro = new JPanel(new BorderLayout()); centro.setOpaque(false); centro.setBorder(new EmptyBorder(12,24,24,24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); centro.add(msg, BorderLayout.NORTH); centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(top, BorderLayout.BEFORE_FIRST_LINE); add(centro, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        msg.setText("Cargando...");
        new SwingWorker<List<Cliente>, Void>() { Exception err; @Override protected List<Cliente> doInBackground(){ try { return config.obtenerClientes().listarClientes(sesion.getSesion()); } catch(Exception ex){ err=ex; return List.of(); } }
            @Override protected void done(){ modelo.setRowCount(0); try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch(Exception ignored){} if(err!=null){ msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); return; } try{ List<Cliente> l=get(); msg.setForeground(Estilos.TEXTO_SECUNDARIO); msg.setText("Clientes: "+l.size()); for(Cliente c:l) modelo.addRow(new Object[]{c.obtenerIdentificacion(), c.obtenerNombre(), c.obtenerCorreo(), c.obtenerTelefono(), c.obtenerEstado()}); }catch(Exception e){ msg.setForeground(Estilos.ERROR); msg.setText(e.getMessage()); } }
        }.execute();
    }

    private String idSeleccionado() { int r = tabla.getSelectedRow(); return r < 0 ? null : String.valueOf(modelo.getValueAt(r,0)); }

    private void verDetalle() {
        String id = idSeleccionado(); if (id == null) { msg.setForeground(Estilos.ADVERTENCIA); msg.setText("Selecciona un cliente."); return; }
        new SwingWorker<String, Void>() { Exception err; @Override protected String doInBackground(){ try { var s = sesion.getSesion(); Cliente c = config.obtenerClientes().consultar(s,id); List<Cuenta> cuentas = config.obtenerCuentas().consultarPorCliente(s,id); StringBuilder sb = new StringBuilder(); sb.append("Nombre: ").append(c.obtenerNombre()).append("\nIdentificación: ").append(c.obtenerIdentificacion()).append("\nCorreo: ").append(c.obtenerCorreo()).append("\nTeléfono: ").append(c.obtenerTelefono()).append("\nEstado: ").append(c.obtenerEstado()).append("\n\nCuentas:\n"); for(Cuenta cu:cuentas) sb.append("- ").append(cu.obtenerNumeroCuenta()).append(" | ").append(cu.obtenerTipoCuenta()).append(" | ").append(cu.obtenerEstado()).append(" | ").append(UtilFormato.moneda(cu.consultarSaldo())).append("\n"); if(cuentas.isEmpty()) sb.append("(sin cuentas)\n"); return sb.toString(); } catch(Exception ex){ err=ex; return null; } }
            @Override protected void done(){ if(err!=null){ JOptionPane.showMessageDialog(PanelAdminClientes.this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE); return; } try { JOptionPane.showMessageDialog(PanelAdminClientes.this, new JScrollPane(new JTextArea(get(), 18, 50)), "Detalle del cliente", JOptionPane.INFORMATION_MESSAGE); } catch(Exception e){} }
        }.execute();
    }

    private void cambiarEstado(EstadoUsuario estado) {
        String id = idSeleccionado(); if (id == null) { msg.setForeground(Estilos.ADVERTENCIA); msg.setText("Selecciona un cliente."); return; }
        int conf = JOptionPane.showConfirmDialog(this, "¿Cambiar estado del cliente " + id + " a " + estado + "?", "Confirmar", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;
        new SwingWorker<Void, Void>() { Exception err; @Override protected Void doInBackground(){ try { config.obtenerClientes().cambiarEstado(sesion.getSesion(), id, estado); } catch(Exception ex){ err=ex; } return null; }
            @Override protected void done(){ if(err!=null){ msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); } else { msg.setForeground(Estilos.EXITO); msg.setText("Estado actualizado."); refrescar(); } }
        }.execute();
    }
}
