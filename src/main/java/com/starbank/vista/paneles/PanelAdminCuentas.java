package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.TareaSesion;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.controlador.gateway.GatewayAdminLocal;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.stream.Collectors;

public class PanelAdminCuentas extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayAdmin admin; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Cuentas", "Gestión administrativa de cuentas");
    private final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Número","Cliente","Tipo","Estado","Saldo"},0){ public boolean isCellEditable(int r,int c){return false;} };
    private final JTable tabla = new JTable(modelo);
    private final JTextField txtBuscar = new JTextField(16);
    private final JComboBox<String> cbTipo = new JComboBox<>(new String[]{"Todos","AHORROS","CORRIENTE"});
    private final JComboBox<String> cbEstado = new JComboBox<>(new String[]{"Todos","ACTIVA","BLOQUEADA","CERRADA"});
    private final JLabel msg = new JLabel(" ");
    private final JProgressBar progreso = new JProgressBar();
    private List<Cuenta> todas = List.of();
    private boolean ocupada;

    public PanelAdminCuentas(ConfiguracionServicios config, SesionControlador sesion) { this(new GatewayAdminLocal(config), sesion); }
    public PanelAdminCuentas(GatewayAdmin admin, SesionControlador sesion) {
        this.admin=admin; this.sesion=sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        tabla.setRowHeight(28);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0)); top.setOpaque(false); top.setBorder(new EmptyBorder(12,24,0,24));
        top.add(new JLabel("Buscar:")); top.add(txtBuscar); top.add(new JLabel("Tipo:")); top.add(cbTipo); top.add(new JLabel("Estado:")); top.add(cbEstado);
        BotonPrimario filtrar = new BotonPrimario("Filtrar"); filtrar.setPreferredSize(new Dimension(110,38)); filtrar.addActionListener(e -> aplicarFiltro());
        BotonSecundario crear = new BotonSecundario("Crear cuenta"); crear.addActionListener(e -> crearCuenta());
        BotonSecundario bloquear = new BotonSecundario("Bloquear"); bloquear.addActionListener(e -> cambiarBloqueo(true));
        BotonSecundario desbloquear = new BotonSecundario("Desbloquear"); desbloquear.addActionListener(e -> cambiarBloqueo(false));
        progreso.setIndeterminate(true); progreso.setVisible(false); progreso.setPreferredSize(new Dimension(90,8));
        top.add(filtrar); top.add(crear); top.add(bloquear); top.add(desbloquear); top.add(progreso);
        JPanel centro = new JPanel(new BorderLayout()); centro.setOpaque(false); centro.setBorder(new EmptyBorder(12,24,24,24));
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); centro.add(msg, BorderLayout.NORTH); centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(top, BorderLayout.BEFORE_FIRST_LINE); add(centro, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        if (ocupada) return; ocupada=true; progreso.setVisible(true); msg.setText("Cargando...");
        TareaSesion.ejecutar(sesion, s -> new Object[]{sesion.usuarioActual().obtenerNombre(), admin.listarCuentas(s)},
                datos -> { encabezado.setUsuario((String) datos[0]); @SuppressWarnings("unchecked") List<Cuenta> lista=(List<Cuenta>)datos[1]; todas=lista; aplicarFiltro(); },
                err -> { msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()==null?"Error inesperado.":err.getMessage()); },
                () -> { ocupada=false; progreso.setVisible(false); });
    }

    private void aplicarFiltro() {
        String q = txtBuscar.getText()==null?"":txtBuscar.getText().trim().toLowerCase();
        String tipo = String.valueOf(cbTipo.getSelectedItem()); String est = String.valueOf(cbEstado.getSelectedItem());
        List<Cuenta> filtradas = todas.stream().filter(c -> {
            String titular = (c.obtenerCliente().obtenerIdentificacion()+" "+c.obtenerCliente().obtenerNombre()).toLowerCase();
            boolean okQ = q.isEmpty() || c.obtenerNumeroCuenta().toLowerCase().contains(q) || titular.contains(q);
            boolean okT = "Todos".equals(tipo) || c.obtenerTipoCuenta().name().equals(tipo);
            boolean okE = "Todos".equals(est) || c.obtenerEstado().name().equals(est);
            return okQ && okT && okE;
        }).collect(Collectors.toList());
        modelo.setRowCount(0);
        for(Cuenta c:filtradas) modelo.addRow(new Object[]{c.obtenerNumeroCuenta(), c.obtenerCliente().obtenerIdentificacion()+" - "+c.obtenerCliente().obtenerNombre(), c.obtenerTipoCuenta(), c.obtenerEstado(), UtilFormato.moneda(c.consultarSaldo())});
        msg.setForeground(Estilos.TEXTO_SECUNDARIO); msg.setText("Cuentas: " + filtradas.size());
    }

    private String numeroSeleccionado() { int r=tabla.getSelectedRow(); return r<0?null:String.valueOf(modelo.getValueAt(r,0)); }

    private void crearCuenta() {
        JTextField id = new JTextField(); JComboBox<TipoCuenta> tipo = new JComboBox<>(TipoCuenta.values());
        int op = JOptionPane.showConfirmDialog(this, new Object[]{"Identificación del cliente:", id, "Tipo de cuenta:", tipo}, "Crear cuenta", JOptionPane.OK_CANCEL_OPTION);
        if (op != JOptionPane.OK_OPTION) return;
        if (ocupada) return; ocupada=true; progreso.setVisible(true);
        TareaSesion.ejecutar(sesion, s -> { admin.crearCuenta(s, id.getText().trim(), (TipoCuenta) tipo.getSelectedItem()); return null; },
                v -> { msg.setForeground(Estilos.EXITO); msg.setText("Cuenta creada."); refrescar(); },
                err -> { msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()==null?"Error inesperado.":err.getMessage()); },
                () -> { ocupada=false; progreso.setVisible(false); });
    }

    private void cambiarBloqueo(boolean bloquear) {
        String num = numeroSeleccionado(); if (num==null) { msg.setForeground(Estilos.ADVERTENCIA); msg.setText("Selecciona una cuenta."); return; }
        int conf = JOptionPane.showConfirmDialog(this, (bloquear?"¿Bloquear":"¿Desbloquear") + " la cuenta " + num + "?", "Confirmar", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;
        if (ocupada) return; ocupada=true; progreso.setVisible(true);
        TareaSesion.ejecutar(sesion, s -> { if(bloquear) admin.bloquearCuenta(s, num); else admin.desbloquearCuenta(s, num); return null; },
                v -> { msg.setForeground(Estilos.EXITO); msg.setText("Cuenta actualizada."); refrescar(); },
                err -> { msg.setForeground(Estilos.ERROR); msg.setText(err.getMessage()==null?"Error inesperado.":err.getMessage()); },
                () -> { ocupada=false; progreso.setVisible(false); });
    }
}
