package com.starbank.vista.ventanas;

import com.starbank.cliente.remoto.*;
import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.LoginControlador;
import com.starbank.controlador.RegistroControlador;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.gateway.*;
import com.starbank.modelo.enumeraciones.Rol;
import com.starbank.vista.estilos.Estilos;
import com.starbank.vista.paneles.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.Supplier;

public class VentanaPrincipal extends JFrame {
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final Supplier<ConfiguracionServicios> proveedorConfig;
    private final String apiRemota;
    private final boolean modoRemoto;
    private ConfiguracionServicios config;
    private SesionControlador sesionControlador;
    private final PanelCarga panelCarga = new PanelCarga();
    private PanelLogin panelLogin;
    private PanelRegistro panelRegistro;
    private PanelPrincipalCliente panelCliente;
    private PanelPrincipalAdmin panelAdmin;

    public VentanaPrincipal(Supplier<ConfiguracionServicios> proveedorConfig) { this(proveedorConfig, false); }

    public VentanaPrincipal(Supplier<ConfiguracionServicios> proveedorConfig, boolean modoRemoto) {
        super("StarBank - Tu dinero, tus metas, nuestro compromiso");
        this.proveedorConfig = proveedorConfig;
        this.apiRemota = null;
        this.modoRemoto = modoRemoto;
        inicializarVentana();
    }

    public VentanaPrincipal(String apiRemota) {
        super("StarBank - Tu dinero, tus metas, nuestro compromiso");
        this.proveedorConfig = null;
        this.apiRemota = apiRemota;
        this.modoRemoto = true;
        inicializarVentana();
    }

    private void inicializarVentana() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1100, 700);
        setMinimumSize(new Dimension(960, 600));
        setLocationRelativeTo(null);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { confirmarSalida(); }
        });
        root.add(panelCarga, "carga");
        setContentPane(root);
        cards.show(root, "carga");
    }

    public void iniciar() {
        setVisible(true);
        if (modoRemoto) construirAplicacionRemota();
        else cargarServicios();
    }

    private void cargarServicios() {
        panelCarga.setEstado("Inicializando servicios...");
        new SwingWorker<ConfiguracionServicios, Void>() {
            @Override protected ConfiguracionServicios doInBackground() { return proveedorConfig.get(); }
            @Override protected void done() {
                try {
                    config = get();
                    panelCarga.detener();
                    construirAplicacionLocal();
                    cards.show(root, "login");
                } catch (Exception ex) {
                    Throwable causa = ex.getCause() != null ? ex.getCause() : ex;
                    int op = JOptionPane.showOptionDialog(VentanaPrincipal.this,
                            "No se pudo iniciar la aplicación:\n" + causa.getMessage(),
                            "Error de inicialización", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE,
                            null, new Object[]{"Reintentar", "Cerrar"}, "Reintentar");
                    if (op == 0) cargarServicios(); else dispose();
                }
            }
        }.execute();
    }

    private void construirAplicacionRemota() {
        panelCarga.setEstado("Conectando con servidor...");
        java.net.http.HttpClient http = crearHttpClientRemoto();
        GatewayAutenticacion gatewayAuth = new GatewayAutenticacionRemoto(apiRemota, http);
        GatewayRegistro gatewayRegistro = new GatewayRegistroRemoto(apiRemota, http);
        GatewayCliente gatewayCliente = new GatewayClienteRemoto(apiRemota, http);
        GatewayCuenta gatewayCuenta = new GatewayCuentaRemoto(apiRemota, http);
        GatewayTransaccion gatewayTransaccion = new GatewayTransaccionRemoto(apiRemota, http);
        GatewayAdmin gatewayAdmin = new GatewayAdminRemoto(apiRemota, http);
        GatewaySolicitud gatewaySolicitud = new GatewaySolicitudRemoto(apiRemota, http);
        GatewayReporte gatewayReporte = new GatewayReporteRemoto(apiRemota, http);
        sesionControlador = new SesionControlador(gatewayAuth);
        sesionControlador.setAlInvalidarSesion(msg -> manejarSesionInvalida(msg));
        panelLogin = new PanelLogin(() -> cards.show(root, "registro"));
        panelRegistro = new PanelRegistro();
        LoginControlador loginControlador = new LoginControlador(gatewayAuth, sesionControlador, panelLogin, this::navegarPorRol);
        RegistroControlador registroControlador = new RegistroControlador(gatewayRegistro, panelRegistro, () -> cards.show(root, "login"));
        panelLogin.setControlador(loginControlador);
        panelRegistro.setControlador(registroControlador);
        panelCliente = new PanelPrincipalCliente(sesionControlador, this::volverLogin, gatewayCliente, gatewayCuenta, gatewayTransaccion, gatewayAuth, gatewaySolicitud);
        panelAdmin = new PanelPrincipalAdmin(gatewayAdmin, gatewaySolicitud, gatewayReporte, sesionControlador, this::volverLogin);
        root.add(panelLogin, "login");
        root.add(panelRegistro, "registro");
        root.add(panelCliente, "cliente");
        root.add(panelAdmin, "admin");
        panelCarga.detener();
        cards.show(root, "login");
    }

    private java.net.http.HttpClient crearHttpClientRemoto() {
        try {
            java.net.http.HttpClient.Builder b = java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5));
            javax.net.ssl.SSLContext ssl = crearSslContextCliente();
            if (ssl != null) b.sslContext(ssl);
            return b.build();
        } catch (Exception e) {
            throw new IllegalArgumentException("No se pudo configurar el cliente remoto: " + e.getMessage(), e);
        }
    }

    static javax.net.ssl.SSLContext crearSslContextCliente() {
        String ts = System.getenv("STARBANK_TLS_TRUSTSTORE");
        if (ts == null || ts.isBlank()) return null;
        String clave = System.getenv("STARBANK_TLS_TRUSTSTORE_CLAVE");
        String tipo = System.getenv().getOrDefault("STARBANK_TLS_TRUSTSTORE_TIPO", "PKCS12");
        if (clave == null) throw new IllegalArgumentException("Defina STARBANK_TLS_TRUSTSTORE_CLAVE para usar el truststore TLS.");
        try (java.io.FileInputStream fis = new java.io.FileInputStream(ts)) {
            java.security.KeyStore ks = java.security.KeyStore.getInstance(tipo);
            ks.load(fis, clave.toCharArray());
            javax.net.ssl.TrustManagerFactory tmf = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            javax.net.ssl.SSLContext ctx = javax.net.ssl.SSLContext.getInstance("TLS");
            ctx.init(null, tmf.getTrustManagers(), null);
            return ctx;
        } catch (Exception e) {
            throw new IllegalArgumentException("No se pudo configurar el truststore TLS del cliente.", e);
        }
    }

    private void manejarSesionInvalida(String mensaje) {
        if (sesionControlador != null) sesionControlador.limpiarLocal();
        JOptionPane.showMessageDialog(this, mensaje, "Sesión", JOptionPane.WARNING_MESSAGE);
        volverLogin();
    }

    private void construirAplicacionLocal() {
        sesionControlador = new SesionControlador(config);
        sesionControlador.setAlInvalidarSesion(msg -> manejarSesionInvalida(msg));
        panelLogin = new PanelLogin(() -> cards.show(root, "registro"));
        panelRegistro = new PanelRegistro();
        LoginControlador loginControlador = new LoginControlador(config, sesionControlador, panelLogin, this::navegarPorRol);
        RegistroControlador registroControlador = new RegistroControlador(config, panelRegistro, () -> cards.show(root, "login"));
        panelLogin.setControlador(loginControlador);
        panelRegistro.setControlador(registroControlador);
        panelCliente = new PanelPrincipalCliente(config, sesionControlador, this::volverLogin);
        panelAdmin = new PanelPrincipalAdmin(config, sesionControlador, this::volverLogin);
        root.add(panelLogin, "login");
        root.add(panelRegistro, "registro");
        root.add(panelCliente, "cliente");
        root.add(panelAdmin, "admin");
    }

    private JPanel crearPanelRemotoNoDisponible() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Estilos.FONDO);
        JPanel card = new JPanel();
        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(40, 40, 40, 40));
        JLabel t = new JLabel("Módulo administrativo remoto no disponible");
        t.setFont(Estilos.FUENTE_TITULO); t.setForeground(Estilos.TEXTO); t.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel d = new JLabel("<html>La autenticación remota funciona, pero los módulos administrativos aún no están expuestos en modo remoto en esta fase.<br>Use el modo local para administración.</html>");
        d.setFont(Estilos.FUENTE_NORMAL); d.setForeground(Estilos.TEXTO_SECUNDARIO); d.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton cerrar = new JButton("Cerrar sesión");
        cerrar.addActionListener(e -> { if (sesionControlador != null) sesionControlador.cerrar(); volverLogin(); });
        cerrar.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(t); card.add(Box.createVerticalStrut(10)); card.add(d); card.add(Box.createVerticalStrut(20)); card.add(cerrar);
        p.add(card, BorderLayout.NORTH);
        return p;
    }

    private void navegarPorRol(Rol rol) {
        if (rol == Rol.ADMINISTRADOR) {
            cards.show(root, "admin");
            if (panelAdmin != null) panelAdmin.mostrarInicio();
        } else {
            cards.show(root, "cliente");
            if (panelCliente != null) panelCliente.mostrarInicio();
        }
    }

    private void volverLogin() { cards.show(root, "login"); }

    private void confirmarSalida() {
        int op = JOptionPane.showConfirmDialog(this, "¿Desea cerrar StarBank?", "Confirmar salida", JOptionPane.YES_NO_OPTION);
        if (op == JOptionPane.YES_OPTION) {
            if (sesionControlador != null) try { sesionControlador.cerrar(); } catch (Exception ignored) {}
            dispose();
        }
    }
}
