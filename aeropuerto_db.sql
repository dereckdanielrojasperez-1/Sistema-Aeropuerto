-- Script SQL PostgreSQL 18 (pgAdmin 4) - Sistema de Gestion Aeroportuaria CORPAC S.A.
-- Base de datos: aeropuerto_db (10 tablas con integridad referencial + 4 vistas analiticas)

DROP VIEW IF EXISTS v_red_aeropuertos_supervisores;
DROP VIEW IF EXISTS v_equipaje_alertas_iata;
DROP VIEW IF EXISTS v_pasajes_detalle;
DROP VIEW IF EXISTS v_resumen_vuelos_ocupacion;

DROP TABLE IF EXISTS equipaje CASCADE;
DROP TABLE IF EXISTS pasajes CASCADE;
DROP TABLE IF EXISTS pasajeros CASCADE;
DROP TABLE IF EXISTS asientos CASCADE;
DROP TABLE IF EXISTS puertas_embarque CASCADE;
DROP TABLE IF EXISTS rutas CASCADE;
DROP TABLE IF EXISTS supervisores CASCADE;
DROP TABLE IF EXISTS aeropuertos CASCADE;
DROP TABLE IF EXISTS vuelos CASCADE;
DROP TABLE IF EXISTS usuarios CASCADE;

-- 1. Usuarios y Control de Acceso RBAC
CREATE TABLE usuarios (
    usuario VARCHAR(50) PRIMARY KEY,
    clave VARCHAR(100) NOT NULL,
    rol VARCHAR(20) NOT NULL,
    dni VARCHAR(20) NOT NULL,
    nombre VARCHAR(100) NOT NULL
);

INSERT INTO usuarios (usuario, clave, rol, dni, nombre) VALUES
('admin', 'admin123', 'ADMIN', '00000000', 'Administrador Principal CORPAC'),
('operador', 'operador123', 'OPERADOR', '11111111', 'Operador de Vuelos CORPAC'),
('supervisor', 'sup123', 'SUPERVISOR', '22222222', 'Supervisor de Operaciones CORPAC'),
('pasajero', '123456', 'PASAJERO', '72345678', 'Pasajero Comercial')
ON CONFLICT (usuario) DO NOTHING;

-- 2. Vuelos (Arreglo Unidimensional Dinamico)
CREATE TABLE vuelos (
    codigo VARCHAR(20) PRIMARY KEY,
    origen VARCHAR(50) NOT NULL,
    destino VARCHAR(50) NOT NULL,
    fecha VARCHAR(20) NOT NULL,
    hora_salida VARCHAR(10) NOT NULL,
    hora_llegada VARCHAR(10) NOT NULL,
    duracion INT NOT NULL,
    precio_base DOUBLE PRECISION NOT NULL,
    clase_disponible VARCHAR(20) NOT NULL
);

-- 3. Asientos de Cabina (Matriz 10x5 por Vuelo)
CREATE TABLE asientos (
    codigo_vuelo VARCHAR(20) NOT NULL DEFAULT 'CP-2023',
    fila INT NOT NULL,
    columna INT NOT NULL,
    estado INT NOT NULL DEFAULT 0,
    dni_pasajero VARCHAR(20),
    PRIMARY KEY (codigo_vuelo, fila, columna),
    CONSTRAINT fk_asientos_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE CASCADE
);

-- 4. Pasajes y Reservas Confirmadas (TAD Pila LIFO / Emision)
CREATE TABLE pasajes (
    id_pasaje VARCHAR(30) PRIMARY KEY,
    usuario VARCHAR(50) NOT NULL,
    codigo_vuelo VARCHAR(20) NOT NULL,
    dni_pasajero VARCHAR(20) NOT NULL,
    nombre_pasajero VARCHAR(100) NOT NULL,
    fila INT NOT NULL,
    columna INT NOT NULL,
    tarifa_total DOUBLE PRECISION NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'CONFIRMADO',
    CONSTRAINT fk_pasajes_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE CASCADE,
    CONSTRAINT fk_pasajes_usuario FOREIGN KEY (usuario) REFERENCES usuarios(usuario) ON DELETE CASCADE
);

-- 5. Pasajeros Registrados en Check-In / Seleccion de Asiento
CREATE TABLE pasajeros (
    dni VARCHAR(20) PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    clase VARCHAR(20) NOT NULL,
    codigo_vuelo VARCHAR(20),
    asiento_fila INT,
    asiento_columna INT,
    CONSTRAINT fk_pasajeros_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE SET NULL
);

-- 6. Equipaje Facturado y de Cabina (TAD Lista Enlazada Simple)
CREATE TABLE equipaje (
    id VARCHAR(20) PRIMARY KEY,
    dni_pasajero VARCHAR(20) NOT NULL,
    codigo_vuelo VARCHAR(20) NOT NULL DEFAULT 'CP-2023',
    peso DOUBLE PRECISION NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    CONSTRAINT fk_equipaje_vuelo FOREIGN KEY (codigo_vuelo) REFERENCES vuelos(codigo) ON DELETE CASCADE
);

-- 7. Rutas Comerciales (TAD Lista Doblemente Enlazada)
CREATE TABLE rutas (
    id VARCHAR(20) PRIMARY KEY,
    origen VARCHAR(50) NOT NULL,
    destino VARCHAR(50) NOT NULL,
    distancia DOUBLE PRECISION NOT NULL
);

-- 8. Puertas de Embarque (TAD Lista Circular)
CREATE TABLE puertas_embarque (
    numero_puerta VARCHAR(20) PRIMARY KEY,
    terminal VARCHAR(20) NOT NULL,
    estado VARCHAR(20) NOT NULL,
    codigo_vuelo VARCHAR(20)
);

-- 9. Aeropuertos y Terminales (Red Nacional)
CREATE TABLE aeropuertos (
    codigo_iata VARCHAR(10) PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    ciudad VARCHAR(50) NOT NULL,
    total_pistas INT NOT NULL,
    pistas_libres INT NOT NULL,
    capacidad_stands INT NOT NULL,
    aeronaves_actuales INT NOT NULL,
    estado VARCHAR(20) NOT NULL,
    clima VARCHAR(50),
    supervisor_cargo VARCHAR(100)
);

-- 10. Supervisores de Operaciones y Torre de Control
CREATE TABLE supervisores (
    id VARCHAR(20) PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    dni VARCHAR(20) NOT NULL,
    turno VARCHAR(20) NOT NULL,
    rol VARCHAR(50) NOT NULL,
    aeropuerto_asignado VARCHAR(10),
    estado VARCHAR(20) NOT NULL,
    CONSTRAINT fk_supervisores_aeropuerto FOREIGN KEY (aeropuerto_asignado) REFERENCES aeropuertos(codigo_iata) ON DELETE SET NULL
);

-- Vistas Analiticas para Auditoria en pgAdmin 4
CREATE OR REPLACE VIEW v_resumen_vuelos_ocupacion AS
SELECT v.codigo, v.origen, v.destino, v.fecha, v.hora_salida, v.hora_llegada,
       v.precio_base, v.clase_disponible,
       COALESCE(COUNT(CASE WHEN a.estado = 1 THEN 1 END), 0) AS asientos_ocupados,
       (50 - COALESCE(COUNT(CASE WHEN a.estado = 1 THEN 1 END), 0)) AS asientos_libres
FROM vuelos v
LEFT JOIN asientos a ON v.codigo = a.codigo_vuelo
GROUP BY v.codigo, v.origen, v.destino, v.fecha, v.hora_salida, v.hora_llegada, v.precio_base, v.clase_disponible
ORDER BY v.codigo;

CREATE OR REPLACE VIEW v_pasajes_detalle AS
SELECT p.id_pasaje, p.codigo_vuelo, v.origen, v.destino, v.fecha,
       (p.fila + 1)::TEXT || CHR(65 + p.columna) AS asiento,
       p.dni_pasajero, p.nombre_pasajero, p.tarifa_total, p.estado, u.rol AS emitido_por_rol
FROM pasajes p
JOIN vuelos v ON p.codigo_vuelo = v.codigo
JOIN usuarios u ON p.usuario = u.usuario
ORDER BY p.codigo_vuelo, p.fila, p.columna;

CREATE OR REPLACE VIEW v_equipaje_alertas_iata AS
SELECT e.id, e.dni_pasajero, e.codigo_vuelo, v.destino, e.peso, e.tipo,
       CASE WHEN e.peso > 23.0 THEN 'SOBREPESO IATA (>23kg)' ELSE 'DENTRO DE LIMITE' END AS estado_iata
FROM equipaje e
JOIN vuelos v ON e.codigo_vuelo = v.codigo
ORDER BY e.peso DESC, e.id;

CREATE OR REPLACE VIEW v_red_aeropuertos_supervisores AS
SELECT a.codigo_iata, a.nombre AS aeropuerto, a.ciudad,
       a.pistas_libres || '/' || a.total_pistas AS pistas,
       a.capacidad_stands, a.estado AS estado_aeropuerto, a.clima,
       s.id AS id_supervisor, s.nombre AS supervisor, s.turno, s.rol AS especialidad
FROM aeropuertos a
LEFT JOIN supervisores s ON a.codigo_iata = s.aeropuerto_asignado
ORDER BY a.codigo_iata, s.id;
