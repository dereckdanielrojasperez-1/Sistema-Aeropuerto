package com.aeropuerto.servicio;

// Interfaz de Extensibilidad Arquitectónica para nuevos módulos y algoritmos.
public interface ModuloExtensible {

    // Nombre descriptivo del módulo.
    String obtenerNombre();

    // Descripción técnica del módulo y algoritmos empleados.
    String obtenerDescripcion();

    // Inicialización del módulo (carga de recursos o estructuras auxiliares).
    boolean inicializar();

    // Ejecución de una acción o comando dentro del módulo.
    Object ejecutarAccion(String comando, Object... parametros);

    // Estado operativo actual del módulo (Activo, Pausado, Listo, Error).
    String obtenerEstado();
}
