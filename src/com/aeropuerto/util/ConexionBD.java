package com.aeropuerto.util;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

// Conexion JDBC a MySQL 9.7 con auto-inicio local y monitoreo en segundo plano
public class ConexionBD {

    private static final String HOST = "localhost";
    private static final String PUERTO = "3306";
    private static final String BASE_DATOS = "aeropuerto_db";
    private static final String USUARIO = "root";

    private static final String[] CLAVES = {"", "1234", "admin123", "root"};
    private static final String PARAMETROS = "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&createDatabaseIfNotExist=true&connectTimeout=500&socketTimeout=1000";

    private static final String RUTA_MYSQLD = "C:\\Program Files\\MySQL\\MySQL Server 9.7\\bin\\mysqld.exe";
    private static final String RUTA_DATADIR = "C:\\Users\\Computecno\\Documents\\Algoritmos\\mysql_data";

    private static volatile boolean conectado = false;
    private static volatile long tiempoUltimoChequeo = 0L;
    private static final long TTL_CACHE_MS = 6000L;
    private static boolean intentoAutoInicioRealizado = false;

    private static boolean driverCargado = false;
    private static String claveExitosa = "";
    private static String mensajeUltimoEstado = "Modo Local en Memoria RAM.";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            driverCargado = true;
        } catch (ClassNotFoundException e) {
            try {
                Class.forName("com.mysql.jdbc.Driver");
                driverCargado = true;
            } catch (ClassNotFoundException ex) {
                driverCargado = false;
                mensajeUltimoEstado = "Driver JDBC de MySQL no encontrado en el classpath.";
                System.err.println("[ConexionBD] " + mensajeUltimoEstado);
            }
        }

        actualizarEstadoConexionInterno();
        iniciarMonitorSegundoPlano();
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
        }, "CORPAC-MySQL-Heartbeat");
        monitor.setDaemon(true);
        monitor.setPriority(Thread.MIN_PRIORITY);
        monitor.start();
    }

    // Inicia MySQL Server 9.7 automaticamente si el servicio local esta detenido
    private static void intentarIniciarMySQLSiLocal() {
        if (intentoAutoInicioRealizado) return;
        intentoAutoInicioRealizado = true;

        File bin = new File(RUTA_MYSQLD);
        File data = new File(RUTA_DATADIR);
        if (!bin.exists() || !data.exists()) return;

        try {
            ProcessBuilder pb = new ProcessBuilder(
                RUTA_MYSQLD,
                "--datadir=" + RUTA_DATADIR,
                "--port=" + PUERTO
            );
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            pb.start();

            for (int i = 0; i < 40; i++) {
                Thread.sleep(250);
                if (esPuertoAccesible(HOST, 3306, 150)) {
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    // Verifica disponibilidad TCP del puerto MySQL en menos de 50ms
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
        Thread t = new Thread(ConexionBD::actualizarEstadoConexionInterno, "CORPAC-MySQL-Check");
        t.setDaemon(true);
        t.start();
    }

    private static synchronized void actualizarEstadoConexionInterno() {
        if (!driverCargado) {
            conectado = false;
            return;
        }

        int puertoInt = 3306;
        try { puertoInt = Integer.parseInt(PUERTO); } catch (Exception ignored) {}
        if (!esPuertoAccesible(HOST, puertoInt, 50)) {
            intentarIniciarMySQLSiLocal();
            if (!esPuertoAccesible(HOST, puertoInt, 100)) {
                conectado = false;
                mensajeUltimoEstado = "Modo Local en Memoria RAM (MySQL no detectado en " + HOST + ":" + PUERTO + ").";
                tiempoUltimoChequeo = System.currentTimeMillis();
                return;
            }
        }

        String url = "jdbc:mysql://" + HOST + ":" + PUERTO + "/" + BASE_DATOS + PARAMETROS;
        try (Connection con = DriverManager.getConnection(url, USUARIO, claveExitosa)) {
            conectado = true;
            mensajeUltimoEstado = "Conectado a MySQL (" + HOST + ":" + PUERTO + "/" + BASE_DATOS + ")";
            tiempoUltimoChequeo = System.currentTimeMillis();
            return;
        } catch (SQLException e) {
            for (String c : CLAVES) {
                if (!c.equals(claveExitosa)) {
                    try (Connection con2 = DriverManager.getConnection(url, USUARIO, c)) {
                        claveExitosa = c;
                        conectado = true;
                        mensajeUltimoEstado = "Conectado a MySQL (" + HOST + ":" + PUERTO + "/" + BASE_DATOS + ")";
                        tiempoUltimoChequeo = System.currentTimeMillis();
                        return;
                    } catch (SQLException ignored) {}
                }
            }
        }

        conectado = false;
        mensajeUltimoEstado = "No se pudo conectar a MySQL en " + HOST + ":" + PUERTO + ".";
        tiempoUltimoChequeo = System.currentTimeMillis();
    }

    // Retorna conexion activa o null si opera en modo local
    public static Connection obtenerConexion() {
        if (!driverCargado || !conectado) {
            return null;
        }

        String url = "jdbc:mysql://" + HOST + ":" + PUERTO + "/" + BASE_DATOS + PARAMETROS;
        try {
            Connection conexion = DriverManager.getConnection(url, USUARIO, claveExitosa);
            mensajeUltimoEstado = "Conectado a MySQL (" + HOST + ":" + PUERTO + "/" + BASE_DATOS + ")";
            return conexion;
        } catch (SQLException e) {
            conectado = false;
            mensajeUltimoEstado = "Conexión a MySQL interrumpida.";
            return null;
        }
    }

    public static boolean estaConectado() {
        return conectado;
    }

    public static boolean probarConexionManual() {
        intentoAutoInicioRealizado = false;
        actualizarEstadoConexionInterno();
        if (conectado) {
            inicializarTablas();
        }
        return conectado;
    }

    // Crea el esquema relacional de 9 tablas e inserta credenciales iniciales
    public static void inicializarTablas() {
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
                    ") ENGINE=InnoDB"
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
                    "  precio_base DOUBLE NOT NULL," +
                    "  clase_disponible VARCHAR(20) NOT NULL" +
                    ") ENGINE=InnoDB"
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
                    ") ENGINE=InnoDB"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS equipaje (" +
                    "  id VARCHAR(20) PRIMARY KEY," +
                    "  dni_pasajero VARCHAR(20) NOT NULL," +
                    "  codigo_vuelo VARCHAR(20) NOT NULL DEFAULT 'CP-2023'," +
                    "  peso DOUBLE NOT NULL," +
                    "  tipo VARCHAR(20) NOT NULL," +
                    "  CONSTRAINT fk_equipaje_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS rutas (" +
                    "  id VARCHAR(20) PRIMARY KEY," +
                    "  origen VARCHAR(50) NOT NULL," +
                    "  destino VARCHAR(50) NOT NULL," +
                    "  distancia DOUBLE NOT NULL" +
                    ") ENGINE=InnoDB"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS puertas_embarque (" +
                    "  numero_puerta VARCHAR(20) PRIMARY KEY," +
                    "  terminal VARCHAR(20) NOT NULL," +
                    "  estado VARCHAR(20) NOT NULL," +
                    "  codigo_vuelo VARCHAR(20)" +
                    ") ENGINE=InnoDB"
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
                    "  tarifa_total DOUBLE NOT NULL," +
                    "  estado VARCHAR(20) NOT NULL DEFAULT 'CONFIRMADO'," +
                    "  CONSTRAINT fk_pasajes_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE CASCADE," +
                    "  CONSTRAINT fk_pasajes_usuario FOREIGN KEY (usuario) REFERENCES usuarios(usuario) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB"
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
                    ") ENGINE=InnoDB"
                );

                stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS supervisores (" +
                    "  id VARCHAR(20) PRIMARY KEY," +
                    "  nombre VARCHAR(100) NOT NULL," +
                    "  dni VARCHAR(20) NOT NULL," +
                    "  turno VARCHAR(20) NOT NULL," +
                    "  rol VARCHAR(50) NOT NULL," +
                    "  aeropuerto_asignado VARCHAR(10)," +
                    "  estado VARCHAR(20) NOT NULL" +
                    ") ENGINE=InnoDB"
                );

                stmt.executeUpdate("INSERT IGNORE INTO usuarios (usuario, clave, rol, dni, nombre) VALUES ('admin', 'admin123', 'ADMIN', '00000000', 'Administrador Principal CORPAC')");
                stmt.executeUpdate("INSERT IGNORE INTO usuarios (usuario, clave, rol, dni, nombre) VALUES ('operador', 'operador123', 'OPERADOR', '11111111', 'Operador de Vuelos CORPAC')");
                stmt.executeUpdate("INSERT IGNORE INTO usuarios (usuario, clave, rol, dni, nombre) VALUES ('supervisor', 'sup123', 'SUPERVISOR', '22222222', 'Supervisor de Operaciones CORPAC')");
                stmt.executeUpdate("INSERT IGNORE INTO usuarios (usuario, clave, rol, dni, nombre) VALUES ('pasajero', '123456', 'PASAJERO', '72345678', 'Pasajero Comercial')");
            }
        } catch (SQLException e) {
            System.err.println("[ConexionBD] Error al inicializar tablas: " + e.getMessage());
        }
    }

    public static String obtenerMensajeEstado() {
        return mensajeUltimoEstado;
    }
}
