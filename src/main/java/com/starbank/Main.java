package com.starbank;

import com.starbank.configuracion.ConexionPostgres;
import com.starbank.configuracion.ConfiguracionMemoria;
import com.starbank.configuracion.ConfiguracionPostgres;
import com.starbank.configuracion.ConfiguracionServicios;
import com.starbank.servidor.StarBankServidor;
import com.starbank.vista.estilos.Estilos;
import com.starbank.vista.ventanas.VentanaPrincipal;
import com.starbank.excepciones.AccesoDenegadoException;
import com.starbank.excepciones.AutenticacionException;
import com.starbank.excepciones.SesionInvalidaException;
import com.starbank.modelo.entidades.Cuenta;
import com.starbank.modelo.entidades.RegistroActividad;
import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Transaccion;
import com.starbank.modelo.enumeraciones.TipoCuenta;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        List<String> argumentos = args == null ? List.of() : Arrays.asList(args);
        boolean postgres = argumentos.contains("--postgres") || argumentos.contains("--modo=postgres");
        boolean memoria = argumentos.contains("--memoria") || argumentos.contains("--modo=memoria");
        boolean initDb = argumentos.contains("--init-db");
        boolean crearAdmin = argumentos.contains("--crear-admin");
        boolean menu = argumentos.contains("--menu");
        boolean gui = argumentos.contains("--gui");
        boolean servidor = argumentos.contains("--servidor");
        boolean httpDev = argumentos.contains("--http") || argumentos.contains("--inseguro-http");
        String apiRemota = leerArg(argumentos, "--api");
        if (apiRemota == null || apiRemota.isBlank()) apiRemota = System.getenv("STARBANK_API_URL");
        if (apiRemota == null || apiRemota.isBlank()) apiRemota = leerApiDesdeConfig();
        boolean remoto = argumentos.contains("--remoto") || apiRemota != null;
        int puertoDefecto = httpDev ? 8080 : 8443;
        int puerto = leerPuerto(argumentos, puertoDefecto);
        String bind = leerArg(argumentos, "--bind");
        if (bind == null || bind.isBlank()) bind = "127.0.0.1";

        if (servidor) {
            iniciarServidor(postgres || !memoria, puerto, initDb, httpDev, bind);
            return;
        }

        boolean demo = argumentos.contains("--demo") || (!postgres && !remoto && !initDb && !crearAdmin && !menu && !gui);

        if (gui) {
            Estilos.aplicarTema();
            if (remoto) {
                String url = apiRemota != null ? apiRemota : (httpDev ? "http://127.0.0.1:" + puerto : "https://127.0.0.1:" + puerto);
                javax.swing.SwingUtilities.invokeLater(() -> new VentanaPrincipal(url).iniciar());
            } else if (postgres) {
                javax.swing.SwingUtilities.invokeLater(() -> new VentanaPrincipal(() -> {
                    ConexionPostgres cp = ConexionPostgres.desdeEntorno();
                    ConfiguracionPostgres cfg = new ConfiguracionPostgres(cp);
                    if (initDb) cfg.inicializarEsquema();
                    cfg.verificarConexion();
                    return cfg;
                }, false).iniciar());
            } else {
                javax.swing.SwingUtilities.invokeLater(() -> new VentanaPrincipal(ConfiguracionMemoria::new, false).iniciar());
            }
            return;
        }

        if (postgres) {
            ConfiguracionPostgres config = crearConfiguracionPostgres();
            if (initDb) {
                config.inicializarEsquema();
                System.out.println("Esquema PostgreSQL inicializado.");
            }
            if (crearAdmin) {
                crearAdministradorInteractivo(config);
            }
            if (menu) {
                ejecutarMenuSimple(config);
            } else if (demo) {
                System.out.println("Modo PostgreSQL: no se insertan datos ficticios automáticamente. Use --menu, --gui, --init-db o --crear-admin.");
            }
            return;
        }

        ConfiguracionMemoria config = new ConfiguracionMemoria();
        if (demo) ejecutarDemo(config);
        if (menu) ejecutarMenuSimple(config);
    }

    private static void iniciarServidor(boolean postgres, int puerto, boolean initDb, boolean httpDev, String bind) {
        try {
            ConfiguracionServicios config;
            if (postgres) {
                ConfiguracionPostgres cfg = crearConfiguracionPostgres();
                if (initDb) cfg.inicializarEsquema();
                config = cfg;
            } else {
                config = new ConfiguracionMemoria();
            }
            javax.net.ssl.SSLContext ssl = crearSslContextDesdeEntorno();
            if (!httpDev && ssl == null) {
                throw new IllegalArgumentException("HTTPS es el modo habitual. Configure STARBANK_TLS_KEYSTORE, STARBANK_TLS_CLAVE y STARBANK_TLS_TIPO, o use --http solo para desarrollo local explícito.");
            }
            if (httpDev && ssl != null) {
                System.out.println("Aviso: se solicitó --http pero hay TLS configurado; se usará HTTPS.");
            }
            boolean loopback = "127.0.0.1".equals(bind) || "localhost".equalsIgnoreCase(bind) || "::1".equals(bind);
            if (!loopback && !httpDev && ssl == null) {
                throw new IllegalArgumentException("El modo LAN requiere HTTPS. Configure el keystore TLS.");
            }
            if (!loopback) {
                System.out.println("Aviso: modo LAN explícito en " + bind + ". PostgreSQL permanece en localhost; no exponga StarBank a Internet y no deshabilite TLS.");
            }
            StarBankServidor servidor = new StarBankServidor(config, puerto, ssl, bind);
            servidor.iniciar();
            String esquema = servidor.esHttps() ? "https" : "http";
            String nota = servidor.esHttps() ? "HTTPS habilitado con keystore configurado." : "HTTP loopback, configuración temporal de desarrollo (no cumple HTTPS productivo).";
            System.out.println("StarBank servidor iniciado en " + esquema + "://" + bind + ":" + servidor.obtenerPuerto() + " (" + nota + ")");
            System.out.println("Endpoints base: /api/salud, /api/auth/*, /api/clientes/*, /api/cuentas, /api/transacciones, /api/admin/*");
            Runtime.getRuntime().addShutdownHook(new Thread(servidor::detener));
            Thread.currentThread().join();
        } catch (Exception e) {
            System.err.println("No se pudo iniciar el servidor: " + e.getMessage());
            System.exit(1);
        }
    }

    private static javax.net.ssl.SSLContext crearSslContextDesdeEntorno() {
        String keystore = System.getenv("STARBANK_TLS_KEYSTORE");
        if (keystore == null || keystore.isBlank()) return null;
        String clave = System.getenv("STARBANK_TLS_CLAVE");
        String tipo = System.getenv().getOrDefault("STARBANK_TLS_TIPO", "PKCS12");
        if (clave == null) throw new IllegalArgumentException("Defina STARBANK_TLS_CLAVE para usar TLS.");
        try (java.io.FileInputStream fis = new java.io.FileInputStream(keystore)) {
            java.security.KeyStore ks = java.security.KeyStore.getInstance(tipo);
            ks.load(fis, clave.toCharArray());
            javax.net.ssl.KeyManagerFactory kmf = javax.net.ssl.KeyManagerFactory.getInstance(javax.net.ssl.KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(ks, clave.toCharArray());
            javax.net.ssl.SSLContext ctx = javax.net.ssl.SSLContext.getInstance("TLS");
            ctx.init(kmf.getKeyManagers(), null, null);
            return ctx;
        } catch (Exception e) {
            throw new IllegalArgumentException("No se pudo configurar TLS desde el keystore indicado.", e);
        }
    }

    private static int leerPuerto(List<String> args, int defecto) {
        String v = leerArg(args, "--puerto");
        if (v == null) return defecto;
        try { return Integer.parseInt(v); } catch (NumberFormatException e) { return defecto; }
    }

    private static String leerArg(List<String> args, String nombre) {
        String prefijo = nombre + "=";
        for (int i = 0; i < args.size(); i++) {
            String a = args.get(i);
            if (a.startsWith(prefijo)) return a.substring(prefijo.length());
            if (a.equals(nombre) && i + 1 < args.size()) return args.get(i + 1);
        }
        return null;
    }

    private static String leerApiDesdeConfig() {
        java.nio.file.Path[] rutas = new java.nio.file.Path[] {
                java.nio.file.Path.of(System.getProperty("user.home"), ".config", "starbank", "client.properties"),
                java.nio.file.Path.of("starbank-client.properties")
        };
        for (java.nio.file.Path ruta : rutas) {
            if (!java.nio.file.Files.isRegularFile(ruta)) continue;
            java.util.Properties p = new java.util.Properties();
            try (java.io.InputStream in = java.nio.file.Files.newInputStream(ruta)) { p.load(in); }
            catch (Exception ignored) { continue; }
            String api = p.getProperty("starbank.api.url");
            if (api != null && !api.isBlank()) return api.trim();
        }
        return null;
    }

    private static ConfiguracionPostgres crearConfiguracionPostgres() {
        ConfiguracionPostgres config = new ConfiguracionPostgres(ConexionPostgres.desdeEntorno());
        config.verificarConexion();
        return config;
    }

    private static void crearAdministradorInteractivo(ConfiguracionPostgres config) {
        java.util.Scanner scanner = new java.util.Scanner(System.in);
        System.out.print("Identificación admin: "); String id = scanner.nextLine().trim();
        System.out.print("Nombre: "); String nombre = scanner.nextLine().trim();
        System.out.print("Correo: "); String correo = scanner.nextLine().trim();
        System.out.print("Teléfono: "); String telefono = scanner.nextLine().trim();
        System.out.print("Contraseña: "); char[] clave = scanner.nextLine().toCharArray();
        config.crearAdministrador(id, nombre, correo, telefono, clave);
        System.out.println("Administrador creado.");
    }

    static void ejecutarDemo(ConfiguracionServicios config) {
        char[] claveCliente1 = "ClienteUno-21".toCharArray();
        char[] claveCliente2 = "ClienteDos-21".toCharArray();
        char[] claveAdmin = "AdminStar-21".toCharArray();
        char[] claveMala = "incorrecta-21".toCharArray();

        config.obtenerClientes().registrar("C001", "Ana Cliente", "ana@starbank.test", "3000000001", claveCliente1);
        config.obtenerClientes().registrar("C002", "Luis Cliente", "luis@starbank.test", "3000000002", claveCliente2);
        System.out.println("1. Clientes registrados.");

        config.crearAdministrador("A001", "Admin StarBank", "admin@starbank.test", "3000000099", claveAdmin);
        System.out.println("2. Administrador creado internamente.");

        try {
            config.obtenerAutenticacion().iniciarSesion("ana@starbank.test", claveMala);
            throw new IllegalStateException("Debió fallar la autenticación.");
        } catch (AutenticacionException e) {
            System.out.println("3. Autenticación fallida rechazada: " + e.getMessage());
        }

        Sesion sesionAdmin = config.obtenerAutenticacion().iniciarSesion("admin@starbank.test", "AdminStar-21".toCharArray());
        System.out.println("4. Administrador autenticado.");

        Cuenta cuentaAna = config.obtenerCuentas().crear(sesionAdmin, "C001", TipoCuenta.AHORROS);
        Cuenta cuentaLuis = config.obtenerCuentas().crear(sesionAdmin, "C002", TipoCuenta.AHORROS);
        System.out.println("5. Cuentas creadas para ambos clientes.");

        Sesion sesionAna = config.obtenerAutenticacion().iniciarSesion("ana@starbank.test", "ClienteUno-21".toCharArray());
        System.out.println("6. Cliente Ana autenticado.");

        config.obtenerTransacciones().depositar(sesionAna, cuentaAna.obtenerNumeroCuenta(), new BigDecimal("1000000"), "Depósito inicial");
        config.obtenerTransacciones().retirar(sesionAna, cuentaAna.obtenerNumeroCuenta(), new BigDecimal("100000"), "Retiro autorizado");
        System.out.println("7. Depósito y retiro autorizados ejecutados.");

        config.obtenerTransacciones().transferir(sesionAna, cuentaAna.obtenerNumeroCuenta(), cuentaLuis.obtenerNumeroCuenta(), new BigDecimal("200000"), "Transferencia a Luis");
        System.out.println("8. Transferencia autorizada ejecutada.");

        BigDecimal saldoAnaAntes = config.obtenerCuentas().consultarSaldo(sesionAna, cuentaAna.obtenerNumeroCuenta());
        BigDecimal saldoLuisAntes = config.obtenerCuentas().consultar(sesionAdmin, cuentaLuis.obtenerNumeroCuenta()).consultarSaldo();

        try { config.obtenerCuentas().consultarSaldo(sesionAna, cuentaLuis.obtenerNumeroCuenta()); throw new IllegalStateException("Debió rechazar consulta de cuenta ajena."); }
        catch (RuntimeException e) { System.out.println("9. Consulta de saldo ajeno rechazada."); }

        try { config.obtenerTransacciones().retirar(sesionAna, cuentaLuis.obtenerNumeroCuenta(), new BigDecimal("10000"), "Retiro no autorizado"); throw new IllegalStateException("Debió rechazar retiro de cuenta ajena."); }
        catch (RuntimeException e) { System.out.println("10. Retiro de cuenta ajena rechazado."); }

        try { config.obtenerClientes().listarClientes(sesionAna); throw new IllegalStateException("Debió rechazar función administrativa."); }
        catch (AccesoDenegadoException e) { System.out.println("11. Función administrativa rechazada para cliente."); }

        config.obtenerCuentas().bloquear(sesionAdmin, cuentaAna.obtenerNumeroCuenta());
        System.out.println("12. Cuenta bloqueada por administrador.");

        Transaccion rechazada = config.obtenerTransacciones().depositar(sesionAna, cuentaAna.obtenerNumeroCuenta(), new BigDecimal("1000"), "Depósito en cuenta bloqueada");
        if ("RECHAZADA".equals(rechazada.obtenerEstado().name())) System.out.println("13. Operación sobre cuenta bloqueada rechazada.");
        else throw new IllegalStateException("La operación sobre cuenta bloqueada debió ser rechazada.");

        config.obtenerAutenticacion().cerrarSesion(sesionAna.obtenerIdentificador());
        System.out.println("14. Sesión de Ana cerrada.");

        try { config.obtenerCuentas().consultarPorCliente(sesionAna); throw new IllegalStateException("Debió rechazar sesión cerrada."); }
        catch (SesionInvalidaException e) { System.out.println("15. Reutilización de sesión cerrada rechazada."); }

        List<RegistroActividad> registros = config.obtenerAuditoria().listar(sesionAdmin, config.obtenerAutorizacion());
        System.out.println("16. Auditoría consultada por administrador: " + registros.size() + " registro(s).");

        BigDecimal saldoAnaDespues = config.obtenerCuentas().consultar(sesionAdmin, cuentaAna.obtenerNumeroCuenta()).consultarSaldo();
        BigDecimal saldoLuisDespues = config.obtenerCuentas().consultar(sesionAdmin, cuentaLuis.obtenerNumeroCuenta()).consultarSaldo();
        if (saldoAnaAntes.compareTo(saldoAnaDespues) != 0 || saldoLuisAntes.compareTo(saldoLuisDespues) != 0) {
            throw new IllegalStateException("Una operación rechazada modificó saldos.");
        }
        System.out.println("Verificación: operaciones rechazadas no modificaron saldos.");
        NumberFormat formato = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-CO"));
        System.out.println("Saldo Ana: " + formato.format(saldoAnaDespues));
        System.out.println("Saldo Luis: " + formato.format(saldoLuisDespues));
    }

    private static void ejecutarMenuSimple(ConfiguracionServicios config) {
        java.util.Scanner scanner = new java.util.Scanner(System.in);
        Sesion sesion = null;
        System.out.println("\n=== StarBank - Interfaz básica de prueba ===");
        while (true) {
            System.out.println("\n1) Iniciar sesión  2) Ver perfil  3) Mis cuentas  4) Depositar  5) Retirar  6) Transferir  7) Historial  8) Cerrar sesión  0) Salir");
            System.out.print("> ");
            String opcion = scanner.nextLine().trim();
            try {
                if ("0".equals(opcion)) { System.out.println("Saliendo."); return; }
                switch (opcion) {
                    case "1" -> { System.out.print("Correo: "); String correo = scanner.nextLine().trim(); System.out.print("Contraseña: "); char[] clave = scanner.nextLine().toCharArray(); sesion = config.obtenerAutenticacion().iniciarSesion(correo, clave); System.out.println("Sesión iniciada."); }
                    case "2" -> { exigirSesion(sesion); System.out.println(config.obtenerClientes().consultarPerfil(sesion).obtenerNombre()); }
                    case "3" -> { exigirSesion(sesion); for (Cuenta c : config.obtenerCuentas().consultarPorCliente(sesion)) System.out.println(c.obtenerNumeroCuenta() + " | " + c.obtenerTipoCuenta() + " | " + c.consultarSaldo() + " | " + c.obtenerEstado()); }
                    case "4" -> { exigirSesion(sesion); System.out.print("Cuenta: "); String cuenta = scanner.nextLine().trim(); System.out.print("Monto: "); BigDecimal monto = new BigDecimal(scanner.nextLine().trim()); System.out.print("Descripción: "); String desc = scanner.nextLine().trim(); System.out.println(config.obtenerTransacciones().depositar(sesion, cuenta, monto, desc).obtenerEstado()); }
                    case "5" -> { exigirSesion(sesion); System.out.print("Cuenta: "); String cuenta = scanner.nextLine().trim(); System.out.print("Monto: "); BigDecimal monto = new BigDecimal(scanner.nextLine().trim()); System.out.print("Descripción: "); String desc = scanner.nextLine().trim(); System.out.println(config.obtenerTransacciones().retirar(sesion, cuenta, monto, desc).obtenerEstado()); }
                    case "6" -> { exigirSesion(sesion); System.out.print("Origen: "); String origen = scanner.nextLine().trim(); System.out.print("Destino: "); String destino = scanner.nextLine().trim(); System.out.print("Monto: "); BigDecimal monto = new BigDecimal(scanner.nextLine().trim()); System.out.print("Descripción: "); String desc = scanner.nextLine().trim(); System.out.println(config.obtenerTransacciones().transferir(sesion, origen, destino, monto, desc).obtenerEstado()); }
                    case "7" -> { exigirSesion(sesion); System.out.print("Cuenta: "); String cuenta = scanner.nextLine().trim(); for (Transaccion t : config.obtenerTransacciones().historialCuenta(sesion, cuenta)) System.out.println(t.obtenerFechaHora() + " | " + t.obtenerTipo() + " | " + t.obtenerMonto() + " | " + t.obtenerEstado()); }
                    case "8" -> { exigirSesion(sesion); config.obtenerAutenticacion().cerrarSesion(sesion.obtenerIdentificador()); sesion = null; System.out.println("Sesión cerrada."); }
                    default -> System.out.println("Opción no válida.");
                }
            } catch (RuntimeException e) { System.out.println("Error: " + e.getMessage()); }
        }
    }

    private static void exigirSesion(Sesion sesion) {
        if (sesion == null) throw new SesionInvalidaException("Debe iniciar sesión.");
    }
}
