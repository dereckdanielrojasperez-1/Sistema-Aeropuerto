-- NIVEL 3: OPERACION DE VUELOS, MATRIZ DE CABINA 10x5 Y RUTAS COMERCIALES
-- Ejecutar conectado a la base de datos: aeropuerto_db

-- 3.1 Catalogo de vuelos con ocupacion de cabina en tiempo real
SELECT * FROM v_resumen_vuelos_ocupacion;

-- 3.2 Mapa de asientos ocupados decodificados (ej. 1A, 2E) por vuelo y pasajero
SELECT a.codigo_vuelo,
       v.origen || ' -> ' || v.destino AS ruta,
       (a.fila + 1)::TEXT || CHR(65 + a.columna) AS asiento_cabina,
       CASE WHEN a.fila < 3 THEN 'VIP / Ejecutiva' ELSE 'Turista' END AS clase_cabina,
       CASE WHEN a.columna IN (0, 4) THEN 'Ventana' WHEN a.columna IN (2, 3) THEN 'Pasillo' ELSE 'Centro' END AS ubicacion,
       a.dni_pasajero
FROM asientos a
JOIN vuelos v ON a.codigo_vuelo = v.codigo
WHERE a.estado = 1
ORDER BY a.codigo_vuelo, a.fila, a.columna;

-- 3.3 Catalogo de rutas comerciales (TAD Lista Doblemente Enlazada)
SELECT id, origen, destino, distancia AS distancia_km
FROM rutas
ORDER BY distancia DESC;
