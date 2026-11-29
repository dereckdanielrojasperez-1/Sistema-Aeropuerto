-- NIVEL 1: ESTRUCTURA DE BASE DE DATOS, TABLAS, VISTAS E INTEGRIDAD REFERENCIAL (pgAdmin 4)
-- Ejecutar conectado a la base de datos: aeropuerto_db

-- 1.1 Resumen de tablas y cantidad actual de registros en aeropuerto_db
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

-- 1.2 Verificacion de claves primarias y foraneas (Integridad Referencial)
SELECT tc.table_name AS tabla,
       tc.constraint_name AS restriccion,
       tc.constraint_type AS tipo,
       kcu.column_name AS columna_origen,
       ccu.table_name AS tabla_referenciada,
       ccu.column_name AS columna_destino,
       rc.delete_rule AS regla_eliminacion
FROM information_schema.table_constraints tc
JOIN information_schema.key_column_usage kcu
  ON tc.constraint_name = kcu.constraint_name AND tc.table_schema = kcu.table_schema
LEFT JOIN information_schema.referential_constraints rc
  ON tc.constraint_name = rc.constraint_name AND tc.table_schema = rc.constraint_schema
LEFT JOIN information_schema.constraint_column_usage ccu
  ON rc.unique_constraint_name = ccu.constraint_name AND rc.unique_constraint_schema = ccu.constraint_schema
WHERE tc.table_schema = 'public'
ORDER BY tc.table_name, tc.constraint_type, tc.constraint_name;

-- 1.3 Listado de vistas analiticas disponibles
SELECT table_name AS vista_analitica
FROM information_schema.views
WHERE table_schema = 'public'
ORDER BY table_name;
