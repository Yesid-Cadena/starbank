package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.TareaSesion;
import com.starbank.controlador.gateway.*;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.modelo.enumeraciones.EstadoTransaccion;
import com.starbank.modelo.enumeraciones.TipoTransaccion;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class PanelMovimientosCliente extends JPanel implements PanelPrincipalCliente.Refrescable {
    private record Datos(List<Cuenta> cuentas, List<Transaccion> movs, String numeroSeleccionado) {}
    private final GatewayCuenta gatewayCuenta; private final GatewayTransaccion gatewayTransaccion; private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Movimientos", "Consulta el historial de tus cuentas");
    private final JComboBox<String> cbCuenta = new JComboBox<>();
    private final JComboBox<String> cbTipo = new JComboBox<>(new String[]{"Todos", "DEPOSITO", "RETIRO", "TRANSFERENCIA"});
    private final JPanel lista = new JPanel();
    private final JProgressBar progreso = new JProgressBar();
    private final BotonPrimario filtrar = new BotonPrimario("Consultar");
    private List<Cuenta> cuentas = List.of();
    private boolean ocupada;

    public PanelMovimientosCliente(ConfiguracionServicios config, SesionControlador sesion) { this(new GatewayCuentaLocal(config), new GatewayTransaccionLocal(config), sesion); }
    public PanelMovimientosCliente(GatewayCuenta gatewayCuenta, GatewayTransaccion gatewayTransaccion, SesionControlador sesion) {
        this.gatewayCuenta = gatewayCuenta; this.gatewayTransaccion = gatewayTransaccion; this.sesion = sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); top.setOpaque(false); top.setBorder(new EmptyBorder(16,24,0,24));
        top.add(new JLabel("Cuenta:")); top.add(cbCuenta); top.add(new JLabel("Tipo:")); top.add(cbTipo);
        filtrar.setPreferredSize(new Dimension(140,40)); filtrar.addActionListener(e -> cargar()); top.add(filtrar);
        progreso.setIndeterminate(true); progreso.setVisible(false); progreso.setPreferredSize(new Dimension(100,8)); top.add(progreso);
        JPanel north = new JPanel(new BorderLayout()); north.setOpaque(false); north.add(top, BorderLayout.CENTER);
        add(north, BorderLayout.BEFORE_FIRST_LINE);
        lista.setOpaque(false); lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS)); lista.setBorder(new EmptyBorder(16,24,24,24));
        JScrollPane sp = new JScrollPane(lista); sp.setBorder(null); sp.getViewport().setBackground(Estilos.FONDO); sp.getVerticalScrollBar().setUnitIncrement(16);
        add(sp, BorderLayout.CENTER);
    }

    @Override public void refrescar() { cargarCuentasYMovimientos(); }

    private void cargarCuentasYMovimientos() {
        if (ocupada) return;
        ocupada = true; progreso.setVisible(true); filtrar.setEnabled(false);
        lista.removeAll(); lista.add(new EstadoVacio("Cargando", "Consultando movimientos...")); lista.revalidate(); lista.repaint();
        TareaSesion.ejecutar(sesion, s -> {
            List<Cuenta> ctas = gatewayCuenta.consultarPorCliente(s);
            return ctas;
        }, ctas -> {
            cuentas = ctas;
            cbCuenta.removeAllItems(); cbCuenta.addItem("Todas mis cuentas");
            for (Cuenta c : cuentas) cbCuenta.addItem(c.obtenerNumeroCuenta() + " - " + c.obtenerTipoCuenta());
            if (cuentas.isEmpty()) { lista.removeAll(); lista.add(new EstadoVacio("Sin cuentas", "No hay cuentas para consultar movimientos.")); lista.revalidate(); lista.repaint(); }
            else cargar();
        }, ex -> { lista.removeAll(); lista.add(new EstadoVacio("Error", ex.getMessage() == null ? "Error inesperado." : ex.getMessage())); lista.revalidate(); lista.repaint(); },
           () -> { ocupada = false; progreso.setVisible(false); filtrar.setEnabled(true); });
    }

    private void cargar() {
        if (ocupada) return;
        if (cuentas.isEmpty()) { cargarCuentasYMovimientos(); return; }
        ocupada = true; progreso.setVisible(true); filtrar.setEnabled(false);
        lista.removeAll(); lista.add(new EstadoVacio("Cargando", "Consultando movimientos...")); lista.revalidate(); lista.repaint();
        int idx = cbCuenta.getSelectedIndex();
        TipoTransaccion tipo = cbTipo.getSelectedIndex() <= 0 ? null : TipoTransaccion.valueOf((String) cbTipo.getSelectedItem());
        String numeroSeleccionado = idx > 0 && idx - 1 < cuentas.size() ? cuentas.get(idx - 1).obtenerNumeroCuenta() : null;
        TareaSesion.ejecutar(sesion, s -> {
            List<Transaccion> movs = numeroSeleccionado == null
                    ? gatewayTransaccion.historialCliente(s, tipo, null, null)
                    : gatewayTransaccion.historialCuenta(s, numeroSeleccionado, tipo, null, null);
            return new Datos(cuentas, movs, numeroSeleccionado);
        }, datos -> render(datos.movs(), datos.numeroSeleccionado()), err -> { lista.removeAll(); lista.add(new EstadoVacio("Error", err.getMessage() == null ? "Error inesperado." : err.getMessage())); lista.revalidate(); lista.repaint(); },
           () -> { ocupada = false; progreso.setVisible(false); filtrar.setEnabled(true); });
    }

    private void render(List<Transaccion> movs, String numeroSeleccionado) {
        lista.removeAll();
        Set<String> propias = cuentas.stream().map(Cuenta::obtenerNumeroCuenta).collect(Collectors.toSet());
        if (movs.isEmpty()) lista.add(new EstadoVacio("Sin movimientos", "No se encontraron movimientos con los filtros seleccionados."));
        for (Transaccion t : movs) {
            JPanel p = new JPanel(new BorderLayout()); p.setBackground(Color.WHITE);
            p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Estilos.BORDE), new EmptyBorder(12,14,12,14)));
            p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72)); p.setAlignmentX(Component.LEFT_ALIGNMENT);
            boolean rechazado = t.obtenerEstado() == EstadoTransaccion.RECHAZADA;
            boolean ingreso; String etiqueta;
            if (numeroSeleccionado != null) { ingreso = numeroSeleccionado.equals(t.obtenerCuentaDestino()); etiqueta = t.obtenerTipo() + " · " + t.obtenerEstado(); }
            else {
                boolean origenPropia = t.obtenerCuentaOrigen() != null && propias.contains(t.obtenerCuentaOrigen());
                boolean destinoPropia = t.obtenerCuentaDestino() != null && propias.contains(t.obtenerCuentaDestino());
                if (origenPropia && destinoPropia) { ingreso = false; etiqueta = t.obtenerTipo() + " interna · " + t.obtenerEstado(); }
                else { ingreso = destinoPropia; etiqueta = t.obtenerTipo() + " · " + t.obtenerEstado(); }
            }
            Color color = rechazado ? Estilos.ADVERTENCIA : (etiqueta.contains("interna") ? Estilos.AZUL_ACCION : (ingreso ? Estilos.EXITO : Estilos.ERROR));
            String signo = rechazado || etiqueta.contains("interna") ? "" : (ingreso ? "+" : "-");
            JLabel izq = new JLabel("<html><b>" + etiqueta + "</b><br><span style='color:#64748B'>" + UtilFormato.fecha(t.obtenerFechaHora()) + " · " + t.obtenerDescripcion() + "</span></html>");
            JLabel der = new JLabel(signo + UtilFormato.moneda(t.obtenerMonto()));
            der.setFont(Estilos.FUENTE_NORMAL.deriveFont(Font.BOLD)); der.setForeground(color);
            p.add(izq, BorderLayout.CENTER); p.add(der, BorderLayout.EAST);
            lista.add(p); lista.add(Box.createVerticalStrut(8));
        }
        lista.revalidate(); lista.repaint();
    }
}
