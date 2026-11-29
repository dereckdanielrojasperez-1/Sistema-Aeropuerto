package com.aeropuerto.util;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// Conexion JDBC a PostgreSQL 18 (compatible con pgAdmin 4) y monitoreo en segundo plano
public class ConexionBD {

    private static final String HOST = obtenerConfig("PGHOST", "localhost");
    private static final String PUERTO = obtenerConfig("PGPORT", "5432");
    private static final String BASE_DATOS = sanitizarNombreBD(obtenerConfig("AEROPUERTO_DB_NAME", "aeropuerto_db"));
    private static final String USUARIO = obtenerConfig("PGUSER", "postgres");

    private static final String[] CLAVES = construirListaClaves();
    private static final String PARAMETROS = "?connectTimeout=2&socketTimeout=5&ApplicationName=CORPAC_Aeropuerto";
    private static final String SERVICIO_WINDOWS = "postgresql-x64-18";

    private static volatile boolean conectado = false;
    private static volatile long tiempoUltimoChequeo = 0L;
    private static final long TTL_CACHE_MS = 6000L;
    private static boolean intentoAutoInicioRealizado = false;
    private static boolean tablasInicializadas = false;

    private static boolean driverCargado = false;
    private static String claveExitosa = CLAVES[0];
    private static String mensajeUltimoEstado = "Modo Local en Memoria RAM.";

    static {
        try {
            Class.forName("org.postgresql.Driver");
            driverCargado = true;
        } catch (ClassNotFoundException e) {
            driverCargado = false;
            mensajeUltimoEstado = "Driver JDBC de PostgreSQL no encontrado en el classpath.";
            System.err.println("[ConexionBD] " + mensajeUltimoEstado);
        }

        actualizarEstadoConexionInterno();
        iniciarMonitorSegundoPlano();
    }

    private static String obtenerConfig(String env, String defecto) {
        String valor = System.getenv(env);
        return (valor != null && !valor.trim().isEmpty()) ? valor.trim() : defecto;
    }

    private static String sanitizarNombreBD(String nombre) {
        if (nombre == null || !nombre.matches("[a-zA-Z0-9_]+")) {
            return "aeropuerto_db";
        }
        return nombre;
    }

    private static String[] construirListaClaves() {
        List<String> lista = new ArrayList<>();
        String envPass = System.getenv("PGPASSWORD");
        if (envPass != null) lista.add(envPass);
        for (String c : new String[]{"123", "postgres", "admin123", "1234", ""}) {
            if (!lista.contains(c)) lista.add(c);
        }
        return lista.toArray(new String[0]);
    }

    private static void iniciarMonitorSegundoPlano() {
        Thread monitor = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(TTL_CACHE_MS);
                    actualizarEstadoConexionInterno();
                } catch (InterruptedException ie) {
                    break;
                } catch (Exception ignored) {}
            }
        }, "CORPAC-PostgreSQL-Heartbeat");
        monitor.setDaemon(true);
        monitor.setPriority(Thread.MIN_PRIORITY);
        monitor.start();
    }

    // Intenta iniciar el servicio local postgresql-x64-18 si no responde el puerto
    private static void intentarIniciarPostgreSQLSiLocal() {
        if (intentoAutoInicioRealizado) return;
        intentoAutoInicioRealizado = true;

        try {
            ProcessBuilder pb = new ProcessBuilder("net", "start", SERVICIO_WINDOWS);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            pb.start();

            for (int i = 0; i < 20; i++) {
                Thread.sleep(250);
                if (esPuertoAccesible(HOST, parsePuerto(), 150)) {
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    private static int parsePuerto() {
        try {
            return Integer.parseInt(PUERTO);
        } catch (Exception e) {
            return 5432;
        }
    }

    // Verifica disponibilidad TCP del puerto PostgreSQL
    private static boolean esPuertoAccesible(String host, int puerto, int timeoutMs) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, puerto), timeoutMs);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static void invalidarCache() {
        tiempoUltimoChequeo = 0L;
        Thread t = new Thread(ConexionBD::actualizarEstadoConexionInterno, "CORPAC-PostgreSQL-Check");
        t.setDaemon(true);
        t.start();
    }

    private static boolean intentarConectarOProvisionar(String password) {
        String urlBase = "jdbc:postgresql://" + HOST + ":" + PUERTO + "/" + BASE_DATOS + PARAMETROS;
        try (Connection con = DriverManager.getConnection(urlBase, USUARIO, password)) {
            claveExitosa = password;
            conectado = true;
            mensajeUltimoEstado = "Conectado a PostgreSQL 18 (" + HOST + ":" + PUERTO + "/" + BASE_DATOS + ")";
            tiempoUltimoChequeo = System.currentTimeMillis();
            return true;
        } catch (SQLException ex) {
            // 3D000 indica que la base de datos aun no existe en el servidor
            if ("3D000".equals(ex.getSQLState())) {
                String urlAdmin = "jdbc:postgresql://" + HOST + ":" + PUERTO + "/postgres" + PARAMETROS;
                try (Connection conAdmin = DriverManager.getConnection(urlAdmin, USUARIO, password)) {
                    boolean existe = false;
                    try (PreparedStatement ps = conAdmin.prepareStatement("SELECT 1 FROM pg_database WHERE datname = ?")) {
                        ps.setString(1, BASE_DATOS);
                        try (ResultSet rs = ps.executeQuery()) {
                            existe = rs.next();
                        }
                    }
                    if (!existe) {
                        try (Statement st = conAdmin.createStatement()) {
                            st.executeUpdate("CREATE DATABASE " + BASE_DATOS + " ENCODING 'UTF8'");
                        }
                    }
                    try (Connection conNueva = DriverManager.getConnection(urlBase, USUARIO, password)) {
                        claveExitosa = password;
                        conectado = true;
                        tablasInicializadas = false;
                        mensajeUltimoEstado = "Conectado a PostgreSQL 18 (" + HOST + ":" + PUERTO + "/" + BASE_DATOS + ")";
                        tiempoUltimoChequeo = System.currentTimeMillis();
                        return true;
                    }
                } catch (SQLException ignored) {}
            }
            return false;
        }
    }

    private static synchronized void actualizarEstadoConexionInterno() {
        if (!driverCargado) {
            conectado = false;
            return;
        }

        int puertoInt = parsePuerto();
        if (!esPuertoAccesible(HOST, puertoInt, 80)) {
            intentarIniciarPostgreSQLSiLocal();
            if (!esPuertoAccesible(HOST, puertoInt, 150)) {
                conectado = false;
                mensajeUltimoEstado = "Modo Local en Memoria RAM (PostgreSQL no detectado en " + HOST + ":" + PUERTO + ").";
                tiempoUltimoChequeo = System.currentTimeMillis();
                return;
            }
        }

        if (intentarConectarOProvisionar(claveExitosa)) {
            return;
        }

        for (String c : CLAVES) {
            if (!c.equals(claveExitosa) && intentarConectarOProvisionar(c)) {
                return;
            }
        }

        conectado = false;
        mensajeUltimoEstado = "No se pudo autenticar en PostgreSQL (" + HOST + ":" + PUERTO + ").";
        tiempoUltimoChequeo = System.currentTimeMillis();
    }

    // Retorna conexion activa o null si opera en modo local
    public static Connection obtenerConexion() {
        if (!driverCargado || !conectado) {
            return null;
        }

        String url = "jdbc:postgresql://" + HOST + ":" + PUERTO + "/" + BASE_DATOS + PARAMETROS;
        try {
            Connection conexion = DriverManager.getConnection(url, USUARIO, claveExitosa);
            mensajeUltimoEstado = "Conectado a PostgreSQL 18 (" + HOST + ":" + PUERTO + "/" + BASE_DATOS + ")";
            return conexion;
        } catch (SQLException e) {
            conectado = false;
            mensajeUltimoEstado = "Conexión a PostgreSQL interrumpida.";
            return null;
        }
    }

    public static boolean estaConectado() {
        return conectado;
    }

    public static boolean probarConexionManual() {
        intentoAutoInicioRealizado = false;
        tablasInicializadas = false;
        actualizarEstadoConexionInterno();
        if (conectado) {
            inicializarTablas();
        }
        return conectado;
    }

    // Crea el esquema relacional de 10 tablas, vistas analiticas e inserta credenciales iniciales
    public static synchronized void inicializarTablas() {
        if (tablasInicializadas && conectado) {
            return;
        }
        try (Connection conexion = obtenerConexion()) {
            if (conexion == null) {
                return;
            }
            try (Statement stmt = conexion.createStatement()) {
                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS usuarios (" +
                    "  usuario VARCHAR(50) PRIMARY KEY," +
                    "  clave VARCHAR(100) NOT NULL," +
                    "  rol VARCHAR(20) NOT NULL," +
                    "  dni VARCHAR(20) NOT NULL," +
                    "  nombre VARCHAR(100) NOT NULL" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS vuelos (" +
                    "  codigo VARCHAR(20) PRIMARY KEY," +
                    "  origen VARCHAR(50) NOT NULL," +
                    "  destino VARCHAR(50) NOT NULL," +
                    "  fecha VARCHAR(20) NOT NULL," +
                    "  hora_salida VARCHAR(10) NOT NULL," +
                    "  hora_llegada VARCHAR(10) NOT NULL," +
                    "  duracion INT NOT NULL," +
                    "  precio_base DOUBLE PRECISION NOT NULL," +
                    "  clase_disponible VARCHAR(20) NOT NULL" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS asientos (" +
                    "  codigo_vuelo VARCHAR(20) NOT NULL DEFAULT 'CP-2023'," +
                    "  fila INT NOT NULL," +
                    "  columna INT NOT NULL," +
                    "  estado INT NOT NULL DEFAULT 0," +
                    "  dni_pasajero VARCHAR(20)," +
                    "  PRIMARY KEY (codigo_vuelo, fila, columna)," +
                    "  CONSTRAINT fk_asientos_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE CASCADE" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS pasajes (" +
                    "  id_pasaje VARCHAR(30) PRIMARY KEY," +
                    "  usuario VARCHAR(50) NOT NULL," +
                    "  codigo_vuelo VARCHAR(20) NOT NULL," +
                    "  dni_pasajero VARCHAR(20) NOT NULL," +
                    "  nombre_pasajero VARCHAR(100) NOT NULL," +
                    "  fila INT NOT NULL," +
                    "  columna INT NOT NULL," +
                    "  tarifa_total DOUBLE PRECISION NOT NULL," +
                    "  estado VARCHAR(20) NOT NULL DEFAULT 'CONFIRMADO'," +
                    "  CONSTRAINT fk_pasajes_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE CASCADE," +
                    "  CONSTRAINT fk_pasajes_usuario FOREIGN KEY (usuario) REFERENCES usuarios(usuario) ON DELETE CASCADE" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS pasajeros (" +
                    "  dni VARCHAR(20) PRIMARY KEY," +
                    "  nombre VARCHAR(100) NOT NULL," +
                    "  clase VARCHAR(20) NOT NULL," +
                    "  codigo_vuelo VARCHAR(20)," +
                    "  asiento_fila INT," +
                    "  asiento_columna INT," +
                    "  CONSTRAINT fk_pasajeros_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE SET NULL" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS equipaje (" +
                    "  id VARCHAR(20) PRIMARY KEY," +
                    "  dni_pasajero VARCHAR(20) NOT NULL," +
                    "  codigo_vuelo VARCHAR(20) NOT NULL DEFAULT 'CP-2023'," +
                    "  peso DOUBLE PRECISION NOT NULL," +
                    "  tipo VARCHAR(20) NOT NULL," +
                    "  CONSTRAINT fk_equipaje_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE CASCADE" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS rutas (" +
                    "  id VARCHAR(20) PRIMARY KEY," +
                    "  origen VARCHAR(50) NOT NULL," +
                    "  destino VARCHAR(50) NOT NULL," +
                    "  distancia DOUBLE PRECISION NOT NULL" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS puertas_embarque (" +
                    "  numero_puerta VARCHAR(20) PRIMARY KEY," +
                    "  terminal VARCHAR(20) NOT NULL," +
                    "  estado VARCHAR(20) NOT NULL," +
                    "  codigo_vuelo VARCHAR(20)" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS aeropuertos (" +
                    "  codigo_iata VARCHAR(10) PRIMARY KEY," +
                    "  nombre VARCHAR(100) NOT NULL," +
                    "  ciudad VARCHAR(50) NOT NULL," +
                    "  total_pistas INT NOT NULL," +
                    "  pistas_libres INT NOT NULL," +
                    "  capacidad_stands INT NOT NULL," +
                    "  aeronaves_actuales INT NOT NULL," +
                    "  estado VARCHAR(20) NOT NULL," +
                    "  clima VARCHAR(50)," +
                    "  supervisor_cargo VARCHAR(100)" +
                    ")"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS supervisores (" +
                    "  id VARCHAR(20) PRIMARY KEY," +
                    "  nombre VARCHAR(100) NOT NULL," +
                    "  dni VARCHAR(20) NOT NULL," +
                    "  turno VARCHAR(20) NOT NULL," +
                    "  rol VARCHAR(50) NOT NULL," +
                    "  aeropuerto_asignado VARCHAR(10)," +
                    "  estado VARCHAR(20) NOT NULL," +
                    "  CONSTRAINT fk_supervisores_aeropuerto FOREIGN KEY (aeropuerto_asignado) REFERENCES aeropuertos(codigo_iata) ON DELETE SET NULL" +
                    ")"
                );

                stmt.executeUpdate("INSERT INTO usuarios (usuario, clave, rol, dni, nombre) VALUES ('admin', 'admin123', 'ADMIN', '00000000', 'Administrador Principal CORPAC') ON CONFLICT (usuario) DO NOTHING");
                stmt.executeUpdate("INSERT INTO usuarios (usuario, clave, rol, dni, nombre) VALUES ('operador', 'operador123', 'OPERADOR', '11111111', 'Operador de Vuelos CORPAC') ON CONFLICT (usuario) DO NOTHING");
                stmt.executeUpdate("INSERT INTO usuarios (usuario, clave, rol, dni, nombre) VALUES ('supervisor', 'sup123', 'SUPERVISOR', '22222222', 'Supervisor de Operaciones CORPAC') ON CONFLICT (usuario) DO NOTHING");
                stmt.executeUpdate("INSERT INTO usuarios (usuario, clave, rol, dni, nombre) VALUES ('pasajero', '123456', 'PASAJERO', '72345678', 'Pasajero Comercial') ON CONFLICT (usuario) DO NOTHING");

                // Vistas analiticas para auditoria operacional en pgAdmin 4
                stmt.executeUpdate(
                    "CREATE OR REPLACE VIEW v_resumen_vuelos_ocupacion AS " +
                    "SELECT v.codigo, v.origen, v.destino, v.fecha, v.hora_salida, v.hora_llegada, " +
                    "v.precio_base, v.clase_disponible, " +
                    "COALESCE(COUNT(CASE WHEN a.estado = 1 THEN 1 END), 0) AS asientos_ocupados, " +
                    "(50 - COALESCE(COUNT(CASE WHEN a.estado = 1 THEN 1 END), 0)) AS asientos_libres " +
                    "FROM vuelos v LEFT JOIN asientos a ON v.codigo = a.codigo_vuelo " +
                    "GROUP BY v.codigo, v.origen, v.destino, v.fecha, v.hora_salida, v.hora_llegada, v.precio_base, v.clase_disponible " +
                    "ORDER BY v.codigo"
                );

                stmt.executeUpdate(
                    "CREATE OR REPLACE VIEW v_pasajes_detalle AS " +
                    "SELECT p.id_pasaje, p.codigo_vuelo, v.origen, v.destino, v.fecha, " +
                    "(p.fila + 1)::TEXT || CHR(65 + p.columna) AS asiento, " +
                    "p.dni_pasajero, p.nombre_pasajero, p.tarifa_total, p.estado, u.rol AS emitido_por_rol " +
                    "FROM pasajes p " +
                    "JOIN vuelos v ON p.codigo_vuelo = v.codigo " +
                    "JOIN usuarios u ON p.usuario = u.usuario " +
                    "ORDER BY p.codigo_vuelo, p.fila, p.columna"
                );

                stmt.executeUpdate(
                    "CREATE OR REPLACE VIEW v_equipaje_alertas_iata AS " +
                    "SELECT e.id, e.dni_pasajero, e.codigo_vuelo, v.destino, e.peso, e.tipo, " +
                    "CASE WHEN e.peso > 23.0 THEN 'SOBREPESO IATA (>23kg)' ELSE 'DENTRO DE LIMITE' END AS estado_iata " +
                    "FROM equipaje e " +
                    "JOIN vuelos v ON e.codigo_vuelo = v.codigo " +
                    "ORDER BY e.peso DESC, e.id"
                );

                stmt.executeUpdate(
                    "CREATE OR REPLACE VIEW v_red_aeropuertos_supervisores AS " +
                    "SELECT a.codigo_iata, a.nombre AS aeropuerto, a.ciudad, a.pistas_libres || '/' || a.total_pistas AS pistas, " +
                    "a.capacidad_stands, a.estado AS estado_aeropuerto, a.clima, " +
                    "s.id AS id_supervisor, s.nombre AS supervisor, s.turno, s.rol AS especialidad " +
                    "FROM aeropuertos a " +
                    "LEFT JOIN supervisores s ON a.codigo_iata = s.aeropuerto_asignado " +
                    "ORDER BY a.codigo_iata, s.id"
                );

                tablasInicializadas = true;
            }
        } catch (SQLException e) {
            System.err.println("[ConexionBD] Error al inicializar tablas en PostgreSQL: " + e.getMessage());
        }
    }

    public static String obtenerMensajeEstado() {
        return mensajeUltimoEstado;
    }

    public static String obtenerPuerto() {
        return PUERTO;
    }

    public static String obtenerBaseDatos() {
        return BASE_DATOS;
    }
}
