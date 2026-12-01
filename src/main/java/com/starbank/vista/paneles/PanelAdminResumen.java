package com.starbank.vista.paneles;

import com.starbank.api.dto.RegistroActividadRespuesta;
import com.starbank.api.dto.ResumenAdminRespuesta;
import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.controlador.gateway.GatewayAdminLocal;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.Consumer;

public class PanelAdminResumen extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayAdmin admin; private final SesionControlador sesion; private final Consumer<String> navegar;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Resumen administrativo", "Vista general del sistema");
    private final JPanel cuerpo = new JPanel();

    public PanelAdminResumen(ConfiguracionServicios config, SesionControlador sesion, Consumer<String> navegar) { this(new GatewayAdminLocal(config), sesion, navegar); }
    public PanelAdminResumen(GatewayAdmin admin, SesionControlador sesion, Consumer<String> navegar) {
        this.admin = admin; this.sesion = sesion; this.navegar = navegar;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        cuerpo.setOpaque(false); cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS)); cuerpo.setBorder(new EmptyBorder(24,24,24,24));
        JScrollPane sp = new JScrollPane(cuerpo); sp.setBorder(null); sp.getViewport().setBackground(Estilos.FONDO); sp.getVerticalScrollBar().setUnitIncrement(16);
        add(sp, BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        cuerpo.removeAll(); cuerpo.add(new JLabel("Cargando información...")); cuerpo.revalidate(); cuerpo.repaint();
        new SwingWorker<ResumenAdminRespuesta, Void>() {
            Exception err;
            @Override protected ResumenAdminRespuesta doInBackground() { try { return admin.resumen(sesion.getSesion()); } catch (Exception ex) { err = ex; return null; } }
            @Override protected void done() {
                cuerpo.removeAll();
                try { encabezado.setUsuario(sesion.usuarioActual().obtenerNombre()); } catch (Exception ignored) {}
                if (err != null) { cuerpo.add(new EstadoVacio("No se pudo cargar el resumen", err.getMessage())); }
                else {
                    try {
                        ResumenAdminRespuesta r = get();
                        JPanel stats = new JPanel(new GridLayout(2,3,12,12)); stats.setOpaque(false); stats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220)); stats.setAlignmentX(Component.LEFT_ALIGNMENT);
                        stats.add(card("Clientes registrados", String.valueOf(r.totalClientes)));
                        stats.add(card("Clientes activos", String.valueOf(r.clientesActivos)));
                        stats.add(card("Clientes inactivos/bloq.", String.valueOf(r.clientesInactivos)));
                        stats.add(card("Cuentas bancarias", String.valueOf(r.totalCuentas)));
                        stats.add(card("Cuentas activas", String.valueOf(r.cuentasActivas)));
                        stats.add(card("Cuentas bloqueadas", String.valueOf(r.cuentasBloqueadas)));
                        cuerpo.add(stats); cuerpo.add(Box.createVerticalStrut(16));
                        cuerpo.add(card("Transacciones registradas", String.valueOf(r.totalTransacciones))); cuerpo.add(Box.createVerticalStrut(16));
                        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.LEFT,10,0)); acciones.setOpaque(false); acciones.setAlignmentX(Component.LEFT_ALIGNMENT);
                        acciones.add(btn("Clientes", "clientes")); acciones.add(btn("Cuentas", "cuentas")); acciones.add(btn("Transacciones", "transacciones")); acciones.add(btn("Auditoría", "auditoria"));
                        cuerpo.add(acciones); cuerpo.add(Box.createVerticalStrut(20));
                        JLabel t = new JLabel("Actividad reciente de seguridad"); t.setFont(Estilos.FUENTE_SUBTITULO); t.setForeground(Estilos.TEXTO); t.setAlignmentX(Component.LEFT_ALIGNMENT);
                        cuerpo.add(t); cuerpo.add(Box.createVerticalStrut(8));
                        if (r.actividadReciente == null || r.actividadReciente.isEmpty()) { cuerpo.add(new JLabel("No hay actividad registrada.")); }
                        else for (RegistroActividadRespuesta a : r.actividadReciente) {
                            JPanel row = tarjeta(); row.setLayout(new BorderLayout()); row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56)); row.setAlignmentX(Component.LEFT_ALIGNMENT);
                            JLabel izq = new JLabel(a.tipoActividad + " · " + (a.identificacionUsuario==null?"-":a.identificacionUsuario));
                            JLabel der = new JLabel(a.resultado); der.setForeground("EXITOSO".equalsIgnoreCase(a.resultado) ? Estilos.EXITO : Estilos.ADVERTENCIA);
                            row.add(izq, BorderLayout.WEST); row.add(der, BorderLayout.EAST); cuerpo.add(row); cuerpo.add(Box.createVerticalStrut(6));
                        }
                    } catch (Exception e) { cuerpo.add(new EstadoVacio("No se pudo cargar el resumen", e.getMessage())); }
                }
                cuerpo.revalidate(); cuerpo.repaint();
            }
        }.execute();
    }
    private JPanel card(String t, String v) { JPanel p = tarjeta(); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS)); JLabel lt=new JLabel(t); lt.setForeground(Estilos.TEXTO_SECUNDARIO); lt.setFont(Estilos.FUENTE_PEQUENA); JLabel lv=new JLabel(v); lv.setFont(new Font("SansSerif",Font.BOLD,24)); lv.setForeground(Estilos.TEXTO); p.add(lt); p.add(Box.createVerticalStrut(6)); p.add(lv); return p; }
    private JPanel tarjeta() { JPanel p=new JPanel(); p.setBackground(Color.WHITE); p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Estilos.BORDE), new EmptyBorder(14,16,14,16))); return p; }
    private JButton btn(String texto, String clave) { BotonPrimario b = new BotonPrimario(texto); b.setPreferredSize(new Dimension(150,42)); b.addActionListener(e -> navegar.accept(clave)); return b; }

    private boolean manejarErrorSesion(Exception err) {
        if (err instanceof com.starbank.excepciones.SesionExpiradaException || err instanceof com.starbank.excepciones.SesionInvalidaException) {
            sesion.notificarSesionInvalida(err);
            return true;
        }
        return false;
    }
}
