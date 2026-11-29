# Sistema de Gestión y Control Aeroportuario - CORPAC S.A.

Aplicación de escritorio en Java SE (JDK 17 / 21 / 25, Swing + FlatLaf) con persistencia relacional en **PostgreSQL 18 (pgAdmin 4)** mediante JDBC (`postgresql-42.7.3.jar`).

## Requisitos
- Java Development Kit (JDK 17, 21 o 25)
- Apache Ant / Apache NetBeans IDE
- PostgreSQL Server 18 + pgAdmin 4 en `localhost:5432` (la aplicación crea automáticamente la base `aeropuerto_db`, las 10 tablas y sus 4 vistas analíticas; si no hay servidor activo, opera en modo local en memoria RAM).

## Compilación y Ejecución
- **Limpiar y compilar JAR:** `clean_and_build.bat` o `ant clean compile jar`
- **Ejecutar aplicación:** `java -jar dist/SistemaDeAeropuerto.jar` o `F6` desde Apache NetBeans IDE
- **Ejecutar pruebas unitarias:** `java -cp "dist/SistemaDeAeropuerto.jar;lib/*" com.aeropuerto.test.TestAuditoriaIntegralTADs`
- **Consultas de verificación en pgAdmin 4:** carpeta `consultas_pgadmin/` (5 scripts por niveles + `TODAS_LAS_CONSULTAS_PGADMIN.sql`).

## Perfiles de Acceso
- **Pasajero:** Reserva directa de vuelos, cabina, equipaje y pase de abordar.
- **Administrador:** `admin` / `admin123`
- **Operador:** `operador` / `operador123`
- **Supervisor:** `supervisor` / `sup123`
