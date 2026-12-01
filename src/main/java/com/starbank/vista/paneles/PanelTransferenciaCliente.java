package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.TareaSesion;
import com.starbank.controlador.gateway.*;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

public class PanelTransferenciaCliente extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayCuenta gatewayCuenta; private final GatewayTransaccion gatewayTransaccion; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Transferir", "Envía dinero entre cuentas StarBank");
    private final JComboBox<String> cbOrigen = new JComboBox<>();
    private final CampoTexto destino = new CampoTexto("Número de cuenta destino");
    private final CampoTexto monto = new CampoTexto("Monto en COP");
    private final CampoTexto descripcion = new CampoTexto("Descripción");
    private final JLabel mensaje = new JLabel(" ");
    private final JLabel lblSaldo = new JLabel("Saldo disponible: -");
    private final JLabel lblEstimado = new JLabel("Saldo estimado: -");
    private final BotonPrimario btn = new BotonPrimario("Confirmar transferencia");
    private final JProgressBar progreso = new JProgressBar();
    private List<Cuenta> cuentas = List.of();
    private boolean ocupada;

    public PanelTransferenciaCliente(ConfiguracionServicios config, SesionControlador sesion) { this(new GatewayCuentaLocal(config), new GatewayTransaccionLocal(config), sesion); }
    public PanelTransferenciaCliente(GatewayCuenta gatewayCuenta, GatewayTransaccion gatewayTransaccion, SesionControlador sesion) {
        this.gatewayCuenta = gatewayCuenta; this.gatewayTransaccion = gatewayTransaccion; this.sesion = sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        JPanel contenido = new JPanel(new GridBagLayout()); contenido.setOpaque(false); contenido.setBorder(new EmptyBorder(24,24,24,24));
        GridBagConstraints gc = new GridBagConstraints(); gc.gridy=0; gc.anchor=GridBagConstraints.NORTHWEST; gc.fill=GridBagConstraints.HORIZONTAL;
        JPanel form = tarjetaForm();
        form.add(titulo("Cuenta origen")); form.add(cbOrigen); form.add(Box.createVerticalStrut(12));
        form.add(titulo("Cuenta destino")); form.add(destino); form.add(Box.createVerticalStrut(12));
        form.add(titulo("Monto (COP)")); form.add(monto); form.add(Box.createVerticalStrut(12));
        form.add(titulo("Descripción")); form.add(descripcion); form.add(Box.createVerticalStrut(12));
        mensaje.setForeground(Estilos.ERROR); mensaje.setAlignmentX(Component.LEFT_ALIGNMENT); form.add(mensaje); form.add(Box.createVerticalStrut(12));
        progreso.setIndeterminate(true); progreso.setVisible(false); progreso.setAlignmentX(Component.LEFT_ALIGNMENT); progreso.setMaximumSize(new Dimension(260,8)); form.add(progreso); form.add(Box.createVerticalStrut(8));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT); btn.setMaximumSize(new Dimension(260,48)); btn.addActionListener(e -> ejecutar()); form.add(btn);
        JPanel resumen = tarjetaForm(); resumen.add(titulo("Resumen")); resumen.add(Box.createVerticalStrut(8)); lblSaldo.setAlignmentX(Component.LEFT_ALIGNMENT); lblEstimado.setAlignmentX(Component.LEFT_ALIGNMENT); lblSaldo.setForeground(Estilos.TEXTO_SECUNDARIO); lblEstimado.setForeground(Estilos.TEXTO_SECUNDARIO); resumen.add(lblSaldo); resumen.add(Box.createVerticalStrut(8)); resumen.add(lblEstimado);
        gc.gridx=0; gc.weightx=0.62; gc.insets=new Insets(0,0,0,12); contenido.add(form, gc); gc.gridx=1; gc.weightx=0.38; gc.insets=new Insets(0,12,0,0); contenido.add(resumen, gc);
        JPanel wrap = new JPanel(new BorderLayout()); wrap.setOpaque(false); wrap.add(contenido, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(wrap); sp.setBorder(null); sp.getViewport().setBackground(Estilos.FONDO); sp.getVerticalScrollBar().setUnitIncrement(16); add(sp, BorderLayout.CENTER);
        cbOrigen.addActionListener(e -> actualizarResumen());
        monto.getCampo().getDocument().addDocumentListener(new javax.swing.event.DocumentListener() { public void insertUpdate(javax.swing.event.DocumentEvent e){actualizarResumen();} public void removeUpdate(javax.swing.event.DocumentEvent e){actualizarResumen();} public void changedUpdate(javax.swing.event.DocumentEvent e){actualizarResumen();} });
    }
    private JPanel tarjetaForm() { JPanel p = new JPanel(); p.setBackground(Color.WHITE); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Estilos.BORDE), new EmptyBorder(24,24,24,24))); return p; }
    private JLabel titulo(String t) { JLabel l = new JLabel(t); l.setFont(Estilos.FUENTE_NORMAL.deriveFont(Font.BOLD)); l.setForeground(Estilos.TEXTO); l.setAlignmentX(Component.LEFT_ALIGNMENT); return l; }
    @Override public void refrescar() {
        if (ocupada) return;
        ocupada = true; progreso.setVisible(true); btn.setEnabled(false);
        TareaSesion.ejecutar(sesion, s -> new Object[]{sesion.usuarioActual().obtenerNombre(), gatewayCuenta.consultarPorCliente(s)},
                datos -> {
                    encabezado.setUsuario((String) datos[0]);
                    @SuppressWarnings("unchecked") List<Cuenta> lista = (List<Cuenta>) datos[1];
                    cuentas = lista; cbOrigen.removeAllItems(); for (Cuenta c : cuentas) cbOrigen.addItem(c.obtenerNumeroCuenta() + " - " + c.obtenerTipoCuenta() + " (" + UtilFormato.moneda(c.consultarSaldo()) + ")");
                    boolean hay = !cuentas.isEmpty();
                    cbOrigen.setEnabled(hay); destino.setEnabled(hay); monto.setEnabled(hay); descripcion.setEnabled(hay);
                    if (!hay) { mensaje.setForeground(Estilos.ADVERTENCIA); mensaje.setText("No tienes cuentas disponibles. Abre una cuenta en Mis cuentas."); }
                    else if (mensaje.getForeground().equals(Estilos.ADVERTENCIA)) mensaje.setText(" ");
                    actualizarResumen();
                }, ex -> { mensaje.setForeground(Estilos.ERROR); mensaje.setText("Error al consultar cuentas: " + ex.getMessage()); },
                () -> { ocupada = false; progreso.setVisible(false); btn.setEnabled(!cuentas.isEmpty()); });
    }
    private void actualizarResumen() {
        if (cbOrigen.getSelectedIndex() < 0 || cbOrigen.getSelectedIndex() >= cuentas.size()) { lblSaldo.setText("Saldo disponible: -"); lblEstimado.setText("Saldo estimado: -"); return; }
        Cuenta c = cuentas.get(cbOrigen.getSelectedIndex()); lblSaldo.setText("Saldo disponible: " + UtilFormato.moneda(c.consultarSaldo()));
        try { BigDecimal v = new BigDecimal(monto.getText().trim().replace(".", "").replace(",", ".")); lblEstimado.setText("Saldo estimado: " + UtilFormato.moneda(c.consultarSaldo().subtract(v))); } catch (Exception e) { lblEstimado.setText("Saldo estimado: -"); }
    }
    private void ejecutar() {
        if (ocupada || cbOrigen.getSelectedIndex() < 0 || cbOrigen.getSelectedIndex() >= cuentas.size()) { if (cbOrigen.getSelectedIndex() < 0) { mensaje.setForeground(Estilos.ERROR); mensaje.setText("Selecciona una cuenta origen."); } return; }
        Cuenta origen = cuentas.get(cbOrigen.getSelectedIndex()); String dest = destino.getText().trim();
        BigDecimal valor; try { valor = new BigDecimal(monto.getText().trim().replace(".", "").replace(",", ".")); } catch (Exception e) { mensaje.setForeground(Estilos.ERROR); mensaje.setText("Monto inválido."); return; }
        int conf = JOptionPane.showConfirmDialog(this, "Confirmar transferencia de " + UtilFormato.moneda(valor) + "\nDesde: " + origen.obtenerNumeroCuenta() + "\nHacia: " + dest, "Confirmar transferencia", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;
        ocupada = true; btn.setEnabled(false); progreso.setVisible(true); mensaje.setText(" ");
        TareaSesion.ejecutar(sesion, s -> gatewayTransaccion.transferir(s, origen.obtenerNumeroCuenta(), dest, valor, descripcion.getText()),
                t -> { mensaje.setForeground(Estilos.EXITO); mensaje.setText("Transferencia procesada. Estado: " + t.obtenerEstado() + ". Comprobante: " + t.obtenerIdentificador()); monto.setText(""); destino.setText(""); descripcion.setText(""); refrescar(); },
                err -> { mensaje.setForeground(Estilos.ERROR); mensaje.setText(err.getMessage()); },
                () -> { ocupada = false; progreso.setVisible(false); btn.setEnabled(!cuentas.isEmpty()); });
    }
}
