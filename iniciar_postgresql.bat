@echo off
title Servidor PostgreSQL 18 - CORPAC
echo Verificando estado de PostgreSQL 18 en puerto 5432...
netstat -ano | findstr :5432 >nul
if %errorLevel% equ 0 (
    echo [OK] PostgreSQL 18 activo y escuchando en localhost:5432 (aeropuerto_db).
    goto fin
)

echo Iniciando servicio postgresql-x64-18...
net start postgresql-x64-18
if %errorLevel% equ 0 (
    echo [OK] Servicio PostgreSQL 18 iniciado correctamente.
) else (
    echo [ALERTA] Ejecute este script como Administrador o inicie postgresql-x64-18 desde services.msc.
)

:fin
timeout /t 3
exit
