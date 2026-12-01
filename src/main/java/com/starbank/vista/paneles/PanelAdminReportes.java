package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.controlador.gateway.GatewayAdminLocal;
import com.starbank.excepciones.SesionExpiradaException;
import com.starbank.excepciones.SesionInvalidaException;
import com.starbank.modelo.entidades.Cliente;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import com.starbank.modelo.enumeraciones.TipoTransaccion;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class PanelAdminReportes extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayAdmin admin;
    private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Reportes", "Consolidado financiero y operativo");
    private final JPanel cuerpo = new JPanel();

    public PanelAdminReportes(ConfiguracionServicios config, SesionControlador sesion) {
        this(new GatewayAdminLocal(config), sesion);
    }

    public PanelAdminReportes(GatewayAdmin admin, SesionControlador sesion) {
        this.admin = admin;
        this.sesion = sesion;
        setLayout(new BorderLayout());
        setBackground(Estilos.FONDO);
        add(encabezado, BorderLayout.NORTH);

        cuerpo.setOpaque(false);
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBorder(new EmptyBorder(24, 24, 24, 24));
        JScrollPane sp = new JScrollPane(cuerpo);
        sp.setBorder(null);
        sp.getViewport().setBackground(Estilos.FONDO);
        add(sp, BorderLayout.CENTER);
    }

    @Override
    public void refrescar() {
        cuerpo.removeAll();
        cuerpo.add(new JLabel("Generando reportes..."));
        cuerpo.revalidate();
        cuerpo.repaint();

        new SwingWorker<Void, Void>() {
            List<Cliente> clientes;
            List<Cuenta> cuentas = new ArrayList<>();
            List<Transaccion> txs;
            Exception err;

            @Override
            protected Void doInBackground() {
                try {
                    var s = sesion.getSesion();
                    clientes = admin.listarClientes(s);
                    for (Cliente c : clientes) {
                        cuentas.addAll(admin.cuentasDeCliente(s, c.obtenerIdentificacion()));
                    }
                    txs = admin.listarTransacciones(s);
                } catch (Exception ex) {
                    err = ex;
                }
                return null;
            }

            @Override
            protected void done() {
                cuerpo.removeAll();
                try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch (Exception ignored) {}

                if (err != null) {
                    if (err instanceof SesionExpiradaException || err instanceof SesionInvalidaException) {
                        sesion.notificarSesionInvalida(err);
                        return;
                    }
                    cuerpo.add(new EstadoVacio("Error al generar reportes", err.getMessage()));
                } else {
                    BigDecimal saldoTotal = cuentas.stream()
                            .map(Cuenta::consultarSaldo)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    long cuentasAhorros = cuentas.stream().filter(c -> c.obtenerTipoCuenta() == TipoCuenta.AHORROS).count();
                    long cuentasCorriente = cuentas.size() - cuentasAhorros;

                    BigDecimal totalDepositos = sumarPorTipo(txs, TipoTransaccion.DEPOSITO);
                    BigDecimal totalRetiros = sumarPorTipo(txs, TipoTransaccion.RETIRO);
                    BigDecimal totalTransferencias = sumarPorTipo(txs, TipoTransaccion.TRANSFERENCIA);

                    JPanel grid = new JPanel(new GridLayout(2, 3, 12, 12));
                    grid.setOpaque(false);
                    grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220));
                    grid.setAlignmentX(Component.LEFT_ALIGNMENT);

                    grid.add(tarjetaMetrica("Capital total en cuentas", UtilFormato.moneda(saldoTotal)));
                    grid.add(tarjetaMetrica("Cuentas de Ahorros", String.valueOf(cuentasAhorros)));
                    grid.add(tarjetaMetrica("Cuentas Corrientes", String.valueOf(cuentasCorriente)));
                    grid.add(tarjetaMetrica("Volumen en Depósitos", UtilFormato.moneda(totalDepositos)));
                    grid.add(tarjetaMetrica("Volumen en Retiros", UtilFormato.moneda(totalRetiros)));
                    grid.add(tarjetaMetrica("Volumen en Transferencias", UtilFormato.moneda(totalTransferencias)));

                    cuerpo.add(grid);
                    cuerpo.add(Box.createVerticalStrut(20));

                    BotonPrimario btnActualizar = new BotonPrimario("Actualizar reporte");
                    btnActualizar.setPreferredSize(new Dimension(180, 42));
                    btnActualizar.setAlignmentX(Component.LEFT_ALIGNMENT);
                    btnActualizar.addActionListener(e -> refrescar());
                    cuerpo.add(btnActualizar);
                }
                cuerpo.revalidate();
                cuerpo.repaint();
            }
        }.execute();
    }

    private BigDecimal sumarPorTipo(List<Transaccion> txs, TipoTransaccion tipo) {
        return txs.stream()
                .filter(t -> t.obtenerTipo() == tipo)
                .map(Transaccion::obtenerMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private JPanel tarjetaMetrica(String titulo, String valor) {
        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Estilos.BORDE),
                new EmptyBorder(14, 16, 14, 16)));
        JLabel lt = new JLabel(titulo);
        lt.setForeground(Estilos.TEXTO_SECUNDARIO);
        lt.setFont(Estilos.FUENTE_PEQUENA);
        JLabel lv = new JLabel(valor);
        lv.setFont(new Font("SansSerif", Font.BOLD, 22));
        lv.setForeground(Estilos.TEXTO);
        p.add(lt);
        p.add(Box.createVerticalStrut(6));
        p.add(lv);
        return p;
    }
}