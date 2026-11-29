-- SCRIPT MAESTRO DE VERIFICACION INTEGRAL - SISTEMA AEROPORTUARIO CORPAC S.A.
-- Base de datos PostgreSQL 18: aeropuerto_db (pgAdmin 4)
-- Ejecuta las secciones de arriba hacia abajo o por bloques seleccionados (F5 en Query Tool)

-- [NIVEL 1] CONTEO REAL DE LAS 10 TABLAS DEL SISTEMA
SELECT 'usuarios' AS tabla, COUNT(*) AS registros FROM usuarios
UNION ALL SELECT 'vuelos', COUNT(*) FROM vuelos
UNION ALL SELECT 'asientos (total)', COUNT(*) FROM asientos
UNION ALL SELECT 'asientos (ocupados)', COUNT(*) FROM asientos WHERE estado = 1
UNION ALL SELECT 'pasajes', COUNT(*) FROM pasajes
UNION ALL SELECT 'pasajeros', COUNT(*) FROM pasajeros
UNION ALL SELECT 'equipaje', COUNT(*) FROM equipaje
UNION ALL SELECT 'rutas', COUNT(*) FROM rutas
UNION ALL SELECT 'puertas_embarque', COUNT(*) FROM puertas_embarque
UNION ALL SELECT 'aeropuertos', COUNT(*) FROM aeropuertos
UNION ALL SELECT 'supervisores', COUNT(*) FROM supervisores
ORDER BY tabla;

-- [NIVEL 1B] LLAVES PRIMARIAS, FORANEAS E INTEGRIDAD REFERENCIAL
SELECT tc.table_name AS tabla,
       tc.constraint_name AS restriccion,
       tc.constraint_type AS tipo,
       kcu.column_name AS columna_origen,
       ccu.table_name AS tabla_referenciada,
       rc.delete_rule AS regla_eliminacion
FROM information_schema.table_constraints tc
JOIN information_schema.key_column_usage kcu
  ON tc.constraint_name = kcu.constraint_name AND tc.table_schema = kcu.table_schema
LEFT JOIN information_schema.referential_constraints rc
  ON tc.constraint_name = rc.constraint_name AND tc.table_schema = rc.constraint_schema
LEFT JOIN information_schema.constraint_column_usage ccu
  ON rc.unique_constraint_name = ccu.constraint_name AND rc.unique_constraint_schema = ccu.constraint_schema
WHERE tc.table_schema = 'public'
ORDER BY tc.table_name, tc.constraint_type;

-- [NIVEL 2] SEGURIDAD RBAC, RED DE AEROPUERTOS, SUPERVISORES Y 20 PUERTAS
SELECT usuario, rol, dni, nombre FROM usuarios ORDER BY rol;
SELECT * FROM v_red_aeropuertos_supervisores;
SELECT numero_puerta, terminal, estado, codigo_vuelo FROM puertas_embarque ORDER BY numero_puerta;

-- [NIVEL 3] CATALOGO DE VUELOS, OCUPACION DE CABINA 10x5 Y RUTAS
SELECT * FROM v_resumen_vuelos_ocupacion;
SELECT a.codigo_vuelo, v.origen || ' -> ' || v.destino AS ruta,
       (a.fila + 1)::TEXT || CHR(65 + a.columna) AS asiento,
       a.dni_pasajero
FROM asientos a JOIN vuelos v ON a.codigo_vuelo = v.codigo
WHERE a.estado = 1
ORDER BY a.codigo_vuelo, a.fila, a.columna;
SELECT id, origen, destino, distancia AS distancia_km FROM rutas ORDER BY distancia DESC;

-- [NIVEL 4] PASAJEROS, PASAJES EMITIDOS Y EQUIPAJE CON ALERTA IATA (>23 KG)
SELECT * FROM v_pasajes_detalle;
SELECT dni, nombre, clase, codigo_vuelo, (asiento_fila + 1)::TEXT || CHR(65 + asiento_columna) AS asiento FROM pasajeros ORDER BY dni;
SELECT * FROM v_equipaje_alertas_iata;

-- [NIVEL 5] PANEL KPI EJECUTIVO Y AUDITORIA CERO HUERFANOS
SELECT
    (SELECT COUNT(*) FROM vuelos) AS total_vuelos,
    (SELECT COUNT(*) FROM asientos WHERE estado = 1) AS asientos_ocupados,
    (SELECT COUNT(*) FROM pasajes WHERE estado = 'CONFIRMADO') AS pasajes_confirmados,
    (SELECT COALESCE(ROUND(SUM(tarifa_total)::NUMERIC, 2), 0) FROM pasajes) AS ingresos_soles,
    (SELECT COUNT(*) FROM equipaje) AS maletas_registradas,
    (SELECT COUNT(*) FROM equipaje WHERE peso > 23.0) AS alertas_sobrepeso_iata,
    (SELECT COUNT(*) FROM puertas_embarque) AS puertas_activas,
    (SELECT COUNT(*) FROM aeropuertos) AS aeropuertos_red,
    (SELECT COUNT(*) FROM supervisores) AS supervisores_activos;
