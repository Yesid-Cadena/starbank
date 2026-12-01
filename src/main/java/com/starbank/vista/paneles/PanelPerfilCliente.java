package com.starbank.vista.paneles;

import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.controlador.SesionControlador;
import com.starbank.controlador.TareaSesion;
import com.starbank.controlador.gateway.*;
import com.starbank.modelo.entidades.Cliente;
import com.starbank.vista.componentes.*;
import com.starbank.vista.estilos.Estilos;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Arrays;

public class PanelPerfilCliente extends JPanel implements PanelPrincipalCliente.Refrescable {
    private final GatewayCliente gatewayCliente;
    private final GatewayAutenticacion gatewayAuth;
    private final SesionControlador sesion;
    private final EncabezadoModulo encabezado = new EncabezadoModulo("Mi perfil", "Consulta y actualiza tu información");
    private final CampoTexto nombre = new CampoTexto("Nombre completo");
    private final CampoTexto correo = new CampoTexto("Correo electrónico");
    private final CampoTexto telefono = new CampoTexto("Teléfono");
    private final JLabel info = new JLabel(" ");
    private final JLabel msgPerfil = new JLabel(" ");
    private final CampoClave claveActual = new CampoClave("Contraseña actual");
    private final CampoClave claveNueva = new CampoClave("Nueva contraseña");
    private final CampoClave claveConfirm = new CampoClave("Confirmar nueva contraseña");
    private final JLabel msgClave = new JLabel(" ");
    private final BotonPrimario guardar = new BotonPrimario("Guardar cambios");
    private final BotonPrimario cambiar = new BotonPrimario("Actualizar contraseña");
    private final JProgressBar progreso = new JProgressBar();
    private boolean ocupada;

    public PanelPerfilCliente(ConfiguracionServicios config, SesionControlador sesion, Runnable alCerrarSesion) { this(new GatewayClienteLocal(config), new GatewayAutenticacionLocal(config), sesion); }
    public PanelPerfilCliente(GatewayCliente gatewayCliente, GatewayAutenticacion gatewayAuth, SesionControlador sesion) {
        this.gatewayCliente = gatewayCliente; this.gatewayAuth = gatewayAuth; this.sesion = sesion;
        setLayout(new BorderLayout()); setBackground(Estilos.FONDO); add(encabezado, BorderLayout.NORTH);
        JPanel c = new JPanel(); c.setOpaque(false); c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS)); c.setBorder(new EmptyBorder(24,24,24,24)); c.setMaximumSize(new Dimension(560, Integer.MAX_VALUE));
        info.setAlignmentX(Component.LEFT_ALIGNMENT); info.setForeground(Estilos.TEXTO_SECUNDARIO); c.add(info); c.add(Box.createVerticalStrut(16));
        c.add(label("Nombre completo")); c.add(nombre); c.add(Box.createVerticalStrut(10));
        c.add(label("Correo electrónico")); c.add(correo); c.add(Box.createVerticalStrut(10));
        c.add(label("Teléfono")); c.add(telefono); c.add(Box.createVerticalStrut(10));
        msgPerfil.setForeground(Estilos.ERROR); c.add(msgPerfil); c.add(Box.createVerticalStrut(8));
        guardar.setMaximumSize(new Dimension(Integer.MAX_VALUE,48)); guardar.addActionListener(e -> guardar()); c.add(guardar);
        c.add(Box.createVerticalStrut(24)); c.add(new JSeparator()); c.add(Box.createVerticalStrut(16));
        JLabel t2 = new JLabel("Cambiar contraseña"); t2.setFont(Estilos.FUENTE_SUBTITULO); t2.setForeground(Estilos.TEXTO); t2.setAlignmentX(Component.LEFT_ALIGNMENT); c.add(t2); c.add(Box.createVerticalStrut(10));
        c.add(label("Contraseña actual")); c.add(claveActual); c.add(Box.createVerticalStrut(10));
        c.add(label("Nueva contraseña")); c.add(claveNueva); c.add(Box.createVerticalStrut(10));
        c.add(label("Confirmar nueva contraseña")); c.add(claveConfirm); c.add(Box.createVerticalStrut(10));
        msgClave.setForeground(Estilos.ERROR); c.add(msgClave); c.add(Box.createVerticalStrut(8));
        cambiar.setMaximumSize(new Dimension(Integer.MAX_VALUE,48)); cambiar.addActionListener(e -> cambiarClave()); c.add(cambiar);
        progreso.setIndeterminate(true); progreso.setVisible(false); progreso.setAlignmentX(Component.LEFT_ALIGNMENT); progreso.setMaximumSize(new Dimension(200,8)); c.add(Box.createVerticalStrut(10)); c.add(progreso);
        JPanel wrap = new JPanel(new GridBagLayout()); wrap.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints(); gc.gridx=0; gc.gridy=0; gc.anchor=GridBagConstraints.NORTHWEST; gc.weightx=1; gc.weighty=1; gc.fill=GridBagConstraints.NONE;
        wrap.add(c, gc);
        JScrollPane sp = new JScrollPane(wrap); sp.setBorder(null); sp.getViewport().setBackground(Estilos.FONDO); sp.getVerticalScrollBar().setUnitIncrement(16); add(sp, BorderLayout.CENTER);
    }
    private JLabel label(String t) { JLabel l = new JLabel(t); l.setFont(Estilos.FUENTE_NORMAL.deriveFont(Font.BOLD)); l.setForeground(Estilos.TEXTO); l.setAlignmentX(Component.LEFT_ALIGNMENT); return l; }

    @Override public void refrescar() {
        if (ocupada) return;
        ocupada = true; ocupacion(true); msgPerfil.setText(" "); msgClave.setText(" ");
        TareaSesion.ejecutar(sesion, s -> gatewayCliente.consultarPerfil(s),
                cl -> { encabezado.setUsuario(cl.obtenerNombre()); info.setText("Documento: " + cl.obtenerIdentificacion() + "  |  Estado: " + cl.obtenerEstado()); nombre.setText(cl.obtenerNombre()); correo.setText(cl.obtenerCorreo()); telefono.setText(cl.obtenerTelefono()); },
                ex -> { msgPerfil.setForeground(Estilos.ERROR); msgPerfil.setText(ex.getMessage() == null ? "Error inesperado." : ex.getMessage()); },
                () -> { ocupada = false; ocupacion(false); });
    }

    private void guardar() {
        if (ocupada) return;
        String n = nombre.getText(), c = correo.getText(), t = telefono.getText();
        ocupada = true; ocupacion(true); msgPerfil.setText(" ");
        TareaSesion.ejecutar(sesion, s -> gatewayCliente.actualizarPerfil(s, n, c, t),
                cl -> { msgPerfil.setForeground(Estilos.EXITO); msgPerfil.setText("Perfil actualizado correctamente."); nombre.setText(cl.obtenerNombre()); correo.setText(cl.obtenerCorreo()); telefono.setText(cl.obtenerTelefono()); encabezado.setUsuario(cl.obtenerNombre()); },
                ex -> { msgPerfil.setForeground(Estilos.ERROR); msgPerfil.setText(ex.getMessage() == null ? "Error inesperado." : ex.getMessage()); },
                () -> { ocupada = false; ocupacion(false); });
    }

    private void cambiarClave() {
        if (ocupada) return;
        char[] actual = claveActual.getPassword(); char[] nueva = claveNueva.getPassword(); char[] conf = claveConfirm.getPassword();
        if (!Arrays.equals(nueva, conf)) { msgClave.setForeground(Estilos.ERROR); msgClave.setText("La confirmación no coincide."); limpiarClaves(); return; }
        ocupada = true; ocupacion(true); msgClave.setText(" ");
        String token = sesion.getSesion() == null ? null : sesion.getSesion().obtenerIdentificador();
        TareaSesion.ejecutar(sesion, s -> gatewayAuth.cambiarClave(token, actual, nueva),
                r -> { sesion.iniciar(r.sesion(), r.usuario()); limpiarClaves(); msgClave.setForeground(Estilos.EXITO); msgClave.setText("Contraseña actualizada. La sesión fue renovada."); },
                ex -> { limpiarClaves(); msgClave.setForeground(Estilos.ERROR); msgClave.setText(ex.getMessage() == null ? "Error inesperado." : ex.getMessage()); },
                () -> { ocupada = false; ocupacion(false); Arrays.fill(actual, '\0'); Arrays.fill(nueva, '\0'); Arrays.fill(conf, '\0'); });
    }

    private void limpiarClaves() { claveActual.limpiar(); claveNueva.limpiar(); claveConfirm.limpiar(); }
    private void ocupacion(boolean v) { progreso.setVisible(v); guardar.setEnabled(!v); cambiar.setEnabled(!v); }
}
