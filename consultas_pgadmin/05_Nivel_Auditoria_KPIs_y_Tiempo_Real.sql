-- NIVEL 5: AUDITORIA INTEGRAL, KPIS Y VERIFICACION DE SINCRONIZACION EN VIVO
-- Ejecutar conectado a la base de datos: aeropuerto_db

-- 5.1 Panel KPI Ejecutivo del Sistema CORPAC S.A.
SELECT
    (SELECT COUNT(*) FROM vuelos) AS total_vuelos,
    (SELECT COUNT(*) FROM asientos WHERE estado = 1) AS asientos_ocupados,
    (SELECT COUNT(*) FROM pasajes WHERE estado = 'CONFIRMADO') AS pasajes_confirmados,
    (SELECT COALESCE(ROUND(SUM(tarifa_total)::NUMERIC, 2), 0) FROM pasajes) AS ingresos_pasajes_soles,
    (SELECT COUNT(*) FROM equipaje) AS maletas_registradas,
    (SELECT COALESCE(ROUND(SUM(peso)::NUMERIC, 2), 0) FROM equipaje) AS carga_equipaje_kg,
    (SELECT COUNT(*) FROM equipaje WHERE peso > 23.0) AS alertas_sobrepeso_iata,
    (SELECT COUNT(*) FROM puertas_embarque) AS puertas_activas,
    (SELECT COUNT(*) FROM aeropuertos) AS aeropuertos_red,
    (SELECT COUNT(*) FROM supervisores) AS supervisores_activos;

-- 5.2 Verificacion de cero registros huerfanos en llaves foraneas
SELECT 'asientos_huerfanos' AS chequeo, COUNT(*) AS incidencias
FROM asientos a LEFT JOIN vuelos v ON a.codigo_vuelo = v.codigo WHERE v.codigo IS NULL
UNION ALL
SELECT 'pasajes_sin_vuelo', COUNT(*)
FROM pasajes p LEFT JOIN vuelos v ON p.codigo_vuelo = v.codigo WHERE v.codigo IS NULL
UNION ALL
SELECT 'pasajes_sin_usuario', COUNT(*)
FROM pasajes p LEFT JOIN usuarios u ON p.usuario = u.usuario WHERE u.usuario IS NULL
UNION ALL
SELECT 'equipaje_sin_vuelo', COUNT(*)
FROM equipaje e LEFT JOIN vuelos v ON e.codigo_vuelo = v.codigo WHERE v.codigo IS NULL
UNION ALL
SELECT 'supervisores_aeropuerto_invalido', COUNT(*)
FROM supervisores s LEFT JOIN aeropuertos a ON s.aeropuerto_asignado = a.codigo_iata
WHERE s.aeropuerto_asignado IS NOT NULL AND a.codigo_iata IS NULL;

-- 5.3 Consulta de monitoreo rapido tras realizar un alta/reserva/edicion desde la app Java
SELECT v.codigo, v.origen, v.destino, v.precio_base,
       COUNT(DISTINCT a.fila || '-' || a.columna) FILTER (WHERE a.estado = 1) AS sillas_ocupadas,
       COUNT(DISTINCT e.id) AS maletas_asociadas
FROM vuelos v
LEFT JOIN asientos a ON v.codigo = a.codigo_vuelo
LEFT JOIN equipaje e ON v.codigo = e.codigo_vuelo
GROUP BY v.codigo, v.origen, v.destino, v.precio_base
ORDER BY v.codigo;
