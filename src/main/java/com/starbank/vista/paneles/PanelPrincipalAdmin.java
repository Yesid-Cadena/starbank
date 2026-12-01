package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.gateway.GatewayAdmin;
import com.starbank.controlador.gateway.GatewayAdminLocal;
import com.starbank.controlador.gateway.GatewaySolicitud;
import com.starbank.controlador.gateway.GatewaySolicitudLocal;
import com.starbank.controlador.gateway.GatewayReporte;
import com.starbank.controlador.gateway.GatewayReporteLocal;
import com.starbank.vista.componentes.BotonMenu;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

public class PanelPrincipalAdmin extends JPanel {
    private final CardLayout cards = new CardLayout();
    private final JPanel contenido = new JPanel(cards);
    private final SesionControlador sesion;
    private final Runnable alCerrarSesion;
    private final Map<String, BotonMenu> botones = new LinkedHashMap<>();
    private final Map<String, Component> paneles = new LinkedHashMap<>();
    private final JLabel lblUsuario = new JLabel(" ");

    public PanelPrincipalAdmin(ConfiguracionServicios config, SesionControlador sesion, Runnable alCerrarSesion) {
        this(new GatewayAdminLocal(config), new GatewaySolicitudLocal(config), new GatewayReporteLocal(config), sesion, alCerrarSesion);
    }

    public PanelPrincipalAdmin(GatewayAdmin admin, GatewaySolicitud solicitudes, GatewayReporte reportes, SesionControlador sesion, Runnable alCerrarSesion) {
        this.sesion = sesion; this.alCerrarSesion = alCerrarSesion;
        setLayout(new BorderLayout());
        add(crearMenu(), BorderLayout.WEST);
        registrar("resumen", new PanelAdminResumen(admin, sesion, this::mostrar));
        registrar("clientes", new PanelAdminClientes(admin, sesion));
        registrar("cuentas", new PanelAdminCuentas(admin, sesion));
        registrar("transacciones", new PanelAdminTransacciones(admin, sesion));
        registrar("solicitudes", new PanelSolicitudes(solicitudes, sesion, true));
        registrar("auditoria", new PanelAdminAuditoria(admin, sesion));
        registrar("reportes", new PanelReportes(reportes, sesion));
        add(contenido, BorderLayout.CENTER);
        seleccionar("resumen");
    }

    private JPanel crearMenu() {
        JPanel menu = new JPanel(new BorderLayout());
        menu.setBackground(Estilos.AZUL_OSCURO);
        menu.setPreferredSize(new Dimension(230, 0));
        menu.setBorder(new EmptyBorder(20, 12, 16, 12));
        JPanel top = new JPanel(); top.setOpaque(false); top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JLabel titulo = new JLabel("StarBank"); titulo.setForeground(Color.WHITE); titulo.setFont(new Font("SansSerif", Font.BOLD, 28));
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel sub = new JLabel("Administración"); sub.setForeground(new Color(0x94A3B8)); sub.setFont(Estilos.FUENTE_PEQUENA); sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(titulo); top.add(Box.createVerticalStrut(2)); top.add(sub); top.add(Box.createVerticalStrut(28));
        agregar(top, "resumen", "Resumen"); agregar(top, "clientes", "Clientes"); agregar(top, "cuentas", "Cuentas");
        agregar(top, "transacciones", "Transacciones"); agregar(top, "solicitudes", "Solicitudes"); agregar(top, "auditoria", "Auditoría"); agregar(top, "reportes", "Reportes");
        JPanel bottom = new JPanel(); bottom.setOpaque(false); bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        lblUsuario.setForeground(new Color(0xCBD5E1)); lblUsuario.setFont(Estilos.FUENTE_PEQUENA); lblUsuario.setAlignmentX(Component.LEFT_ALIGNMENT);
        bottom.add(lblUsuario); bottom.add(Box.createVerticalStrut(10));
        JButton salir = new JButton("Cerrar sesión");
        salir.setAlignmentX(Component.LEFT_ALIGNMENT); salir.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        salir.setFocusPainted(false); salir.setContentAreaFilled(false); salir.setBorderPainted(false);
        salir.setForeground(new Color(0xFCA5A5)); salir.setFont(Estilos.FUENTE_NORMAL.deriveFont(Font.BOLD));
        salir.setHorizontalAlignment(SwingConstants.LEFT); salir.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        salir.addActionListener(e -> { sesion.cerrar(); alCerrarSesion.run(); });
        bottom.add(salir);
        menu.add(top, BorderLayout.NORTH); menu.add(bottom, BorderLayout.SOUTH);
        return menu;
    }

    private void agregar(JPanel top, String clave, String texto) {
        BotonMenu b = new BotonMenu(texto);
        b.addActionListener(e -> mostrar(clave));
        botones.put(clave, b);
        top.add(b); top.add(Box.createVerticalStrut(4));
    }

    private void registrar(String clave, Component c) { paneles.put(clave, c); contenido.add(c, clave); }

    public void mostrar(String clave) {
        seleccionar(clave);
        cards.show(contenido, clave);
        Component c = paneles.get(clave);
        if (c instanceof PanelPrincipalCliente.Refrescable r) r.refrescar();
        actualizarUsuario();
    }

    private void seleccionar(String clave) { botones.forEach((k,b) -> b.setSeleccionado(k.equals(clave))); actualizarUsuario(); }
    private void actualizarUsuario() { try { lblUsuario.setText(sesion.usuarioActual().obtenerNombre()); } catch (Exception e) { lblUsuario.setText(" "); } }
    public void mostrarInicio() { mostrar("resumen"); }

    private boolean manejarErrorSesion(Exception err) {
        if (err instanceof com.starbank.excepciones.SesionExpiradaException || err instanceof com.starbank.excepciones.SesionInvalidaException) {
            sesion.notificarSesionInvalida(err);
            return true;
        }
        return false;
    }
}
