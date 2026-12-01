package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.controlador.gateway.GatewayAdminLocal;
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
import java.util.stream.Collectors;

public class PanelAdminClientes extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayAdmin admin; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Clientes", "Gestión administrativa de clientes");
    private final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Identificación","Nombre","Correo","Teléfono","Estado"},0){ public boolean isCellEditable(int r,int c){return false;} };
    private final JTable tabla = new JTable(modelo);
    private final JTextField txtBuscar = new JTextField(18);
    private final JComboBox<String> cbEstado = new JComboBox<>(new String[]{"Todos","ACTIVO","INACTIVO","BLOQUEADO"});
    private final JLabel msg = new JLabel(" ");
    private List<Cliente> todos = List.of();

    public PanelAdminClientes(ConfiguracionServicios config, SesionControlador sesion) { this(new GatewayAdminLocal(config), sesion); }
    public PanelAdminClientes(GatewayAdmin admin, SesionControlador sesion) {
        this.admin=admin; this.sesion=sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        tabla.setRowHeight(28);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0)); top.setOpaque(false); top.setBorder(new EmptyBorder(12,24,0,24));
        top.add(new JLabel("Buscar:")); top.add(txtBuscar); top.add(new JLabel("Estado:")); top.add(cbEstado);
        BotonPrimario filtrar = new BotonPrimario("Filtrar"); filtrar.setPreferredSize(new Dimension(110,38)); filtrar.addActionListener(e -> aplicarFiltro());
        BotonSecundario ver = new BotonSecundario("Ver detalle"); ver.addActionListener(e -> verDetalle());
        BotonSecundario editar = new BotonSecundario("Editar"); editar.addActionListener(e -> editarCliente());
        BotonSecundario activar = new BotonSecundario("Activar"); activar.addActionListener(e -> cambiarEstado(EstadoUsuario.ACTIVO));
        JButton bloquear = new JButton("Bloquear"); bloquear.addActionListener(e -> cambiarEstado(EstadoUsuario.BLOQUEADO));
        top.add(filtrar); top.add(ver); top.add(editar); top.add(activar); top.add(bloquear);
        JPanel centro = new JPanel(new BorderLayout()); centro.setOpaque(false); centro.setBorder(new EmptyBorder(12,24,24,24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); centro.add(msg, BorderLayout.NORTH); centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(top, BorderLayout.BEFORE_FIRST_LINE); add(centro, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        msg.setText("Cargando...");
        new SwingWorker<List<Cliente>, Void>() { Exception err; @Override protected List<Cliente> doInBackground(){ try { return admin.listarClientes(sesion.getSesion()); } catch(Exception ex){ err=ex; return List.of(); } }
            @Override protected void done(){ try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch(Exception ignored){} if(err!=null){ if(manejarErrorSesion(err)) return; msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); return; } try{ todos=get(); aplicarFiltro(); }catch(Exception e){ msg.setForeground(Estilos.ERROR); msg.setText(e.getMessage()); } }
        }.execute();
    }

    private void aplicarFiltro() {
        String q = txtBuscar.getText()==null?"":txtBuscar.getText().trim().toLowerCase();
        String est = String.valueOf(cbEstado.getSelectedItem());
        List<Cliente> filtrados = todos.stream().filter(c -> {
            boolean okQ = q.isEmpty() || c.obtenerNombre().toLowerCase().contains(q) || c.obtenerIdentificacion().toLowerCase().contains(q) || c.obtenerCorreo().toLowerCase().contains(q);
            boolean okE = "Todos".equals(est) || c.obtenerEstado().name().equals(est);
            return okQ && okE;
        }).collect(Collectors.toList());
        modelo.setRowCount(0);
        for(Cliente c:filtrados) modelo.addRow(new Object[]{c.obtenerIdentificacion(), c.obtenerNombre(), c.obtenerCorreo(), c.obtenerTelefono(), c.obtenerEstado()});
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); msg.setText("Clientes: " + filtrados.size());
    }

    private String idSeleccionado() { int r = tabla.getSelectedRow(); return r < 0 ? null : String.valueOf(modelo.getValueAt(r,0)); }

    private void verDetalle() {
        String id = idSeleccionado(); if (id == null) { msg.setForeground(Estilos.ADVERTENCIA); msg.setText("Selecciona un cliente."); return; }
        new SwingWorker<String, Void>() { Exception err; @Override protected String doInBackground(){ try { var s = sesion.getSesion(); Cliente c = admin.consultarCliente(s,id); List<Cuenta> cuentas = admin.cuentasDeCliente(s,id); StringBuilder sb = new StringBuilder(); sb.append("Nombre: ").append(c.obtenerNombre()).append("\nIdentificación: ").append(c.obtenerIdentificacion()).append("\nCorreo: ").append(c.obtenerCorreo()).append("\nTeléfono: ").append(c.obtenerTelefono()).append("\nEstado: ").append(c.obtenerEstado()).append("\n\nCuentas:\n"); for(Cuenta cu:cuentas) sb.append("- ").append(cu.obtenerNumeroCuenta()).append(" | ").append(cu.obtenerTipoCuenta()).append(" | ").append(cu.obtenerEstado()).append(" | ").append(UtilFormato.moneda(cu.consultarSaldo())).append("\n"); if(cuentas.isEmpty()) sb.append("(sin cuentas)\n"); return sb.toString(); } catch(Exception ex){ err=ex; return null; } }
            @Override protected void done(){ if(err!=null){ if(manejarErrorSesion(err)) return; JOptionPane.showMessageDialog(PanelAdminClientes.this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE); return; } try { JOptionPane.showMessageDialog(PanelAdminClientes.this, new JScrollPane(new JTextArea(get(), 18, 50)), "Detalle del cliente", JOptionPane.INFORMATION_MESSAGE); } catch(Exception e){} }
        }.execute();
    }

    private void editarCliente() {
        String id = idSeleccionado(); if (id == null) { msg.setForeground(Estilos.ADVERTENCIA); msg.setText("Selecciona un cliente."); return; }
        new SwingWorker<Cliente, Void>() { Exception err; @Override protected Cliente doInBackground(){ try { return admin.consultarCliente(sesion.getSesion(), id); } catch(Exception ex){ err=ex; return null; } }
            @Override protected void done(){ if(err!=null){ if(manejarErrorSesion(err)) return; msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); return; } try {
                Cliente c = get();
                JTextField nombre = new JTextField(c.obtenerNombre(), 24);
                JTextField correo = new JTextField(c.obtenerCorreo(), 24);
                JTextField tel = new JTextField(c.obtenerTelefono(), 24);
                Object[] form = {"Nombre:", nombre, "Correo:", correo, "Teléfono:", tel};
                int op = JOptionPane.showConfirmDialog(PanelAdminClientes.this, form, "Editar cliente " + id, JOptionPane.OK_CANCEL_OPTION);
                if (op != JOptionPane.OK_OPTION) return;
                new SwingWorker<Void,Void>() { Exception err2; @Override protected Void doInBackground(){ try { admin.actualizarCliente(sesion.getSesion(), id, nombre.getText().trim(), correo.getText().trim(), tel.getText().trim()); } catch(Exception ex){ err2=ex; } return null; }
                    @Override protected void done(){ if(err2!=null){ if(manejarErrorSesion(err2)) return; msg.setForeground(Estilos.ERROR); msg.setText(err2.getMessage()); } else { msg.setForeground(Estilos.EXITO); msg.setText("Cliente actualizado."); refrescar(); } }
                }.execute();
            } catch(Exception e){ msg.setForeground(Estilos.ERROR); msg.setText(e.getMessage()); } }
        }.execute();
    }

    private void cambiarEstado(EstadoUsuario estado) {
        String id = idSeleccionado(); if (id == null) { msg.setForeground(Estilos.ADVERTENCIA); msg.setText("Selecciona un cliente."); return; }
        int conf = JOptionPane.showConfirmDialog(this, "¿Cambiar estado del cliente " + id + " a " + estado + "?", "Confirmar", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;
        new SwingWorker<Void, Void>() { Exception err; @Override protected Void doInBackground(){ try { admin.cambiarEstadoCliente(sesion.getSesion(), id, estado); } catch(Exception ex){ err=ex; } return null; }
            @Override protected void done(){ if(err!=null){ if(manejarErrorSesion(err)) return; msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()); } else { msg.setForeground(Estilos.EXITO); msg.setText("Estado actualizado."); refrescar(); } }
        }.execute();
    }

    private boolean manejarErrorSesion(Exception err) {
        if (err instanceof com.starbank.excepciones.SesionExpiradaException || err instanceof com.starbank.excepciones.SesionInvalidaException) {
            sesion.notificarSesionInvalida(err);
            return true;
        }
        return false;
    }
}
