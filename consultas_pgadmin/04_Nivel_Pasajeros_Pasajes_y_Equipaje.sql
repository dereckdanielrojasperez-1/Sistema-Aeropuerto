-- NIVEL 4: PASAJEROS, PASAJES CONFIRMADOS Y CONTROL DE EQUIPAJE IATA (>23 KG)
-- Ejecutar conectado a la base de datos: aeropuerto_db

-- 4.1 Detalle completo de pasajes emitidos (JOIN pasajes + vuelos + usuarios)
SELECT * FROM v_pasajes_detalle;

-- 4.2 Pasajeros registrados en check-in y seleccion de cabina
SELECT dni, nombre, clase, codigo_vuelo,
       CASE WHEN asiento_fila IS NOT NULL AND asiento_columna IS NOT NULL
            THEN (asiento_fila + 1)::TEXT || CHR(65 + asiento_columna)
            ELSE 'Sin asignar' END AS asiento
FROM pasajeros
ORDER BY codigo_vuelo, nombre;

-- 4.3 Control de equipaje e identificacion automatica de sobrepeso IATA (> 23.0 kg)
SELECT * FROM v_equipaje_alertas_iata;

-- 4.4 Consolidado de equipaje por pasajero y vuelo
SELECT dni_pasajero, codigo_vuelo,
       COUNT(*) AS cantidad_maletas,
       ROUND(SUM(peso)::NUMERIC, 2) AS peso_total_kg,
       COUNT(*) FILTER (WHERE peso > 23.0) AS maletas_sobrepeso
FROM equipaje
GROUP BY dni_pasajero, codigo_vuelo
ORDER BY peso_total_kg DESC;
