# Sistema de Gestión y Control Aeroportuario - CORPAC S.A.

Aplicación de escritorio en Java SE (JDK 21 / 25, Swing + FlatLaf) con persistencia relacional en MySQL 9.7 (JDBC).

## Requisitos
- Java Development Kit (JDK 17, 21 o 25)
- Apache Ant / Apache NetBeans IDE
- MySQL Server 9.7 (iniciado automáticamente al abrir el sistema o mediante `iniciar_mysql.bat`)

## Compilación y Ejecución
- **Limpiar y compilar JAR:** `clean_and_build.bat` o `ant clean compile jar`
- **Ejecutar aplicación:** `java -jar dist/SistemaDeAeropuerto.jar` o `F6` desde Apache NetBeans IDE
- **Ejecutar pruebas unitarias:** `java -cp "dist/SistemaDeAeropuerto.jar;lib/*" com.aeropuerto.test.TestAuditoriaIntegralTADs`

## Perfiles de Acceso
- **Pasajero:** Reserva directa de vuelos, cabina, equipaje y pase de abordar.
- **Administrador:** `admin` / `admin123`
- **Operador:** `operador` / `operador123`
- **Supervisor:** `supervisor` / `sup123`
