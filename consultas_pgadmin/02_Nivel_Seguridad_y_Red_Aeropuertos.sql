-- NIVEL 2: SEGURIDAD RBAC, RED DE AEROPUERTOS, SUPERVISORES Y PUERTAS DE EMBARQUE
-- Ejecutar conectado a la base de datos: aeropuerto_db

-- 2.1 Perfiles y credenciales de acceso RBAC
SELECT usuario, rol, dni, nombre
FROM usuarios
ORDER BY rol, usuario;

-- 2.2 Red nacional de aeropuertos y asignacion de supervisores (JOIN relacional)
SELECT * FROM v_red_aeropuertos_supervisores;

-- 2.3 Estado detallado de las 20 puertas de embarque (TAD Lista Circular)
SELECT numero_puerta, terminal, estado, codigo_vuelo
FROM puertas_embarque
ORDER BY numero_puerta;

-- 2.4 Resumen de capacidad por terminal
SELECT terminal,
       COUNT(*) AS total_puertas,
       COUNT(*) FILTER (WHERE estado = 'Disponible') AS disponibles,
       COUNT(*) FILTER (WHERE estado <> 'Disponible') AS ocupadas
FROM puertas_embarque
GROUP BY terminal
ORDER BY terminal;
