package com.aeropuerto.dao;

import com.aeropuerto.util.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

// DAO para persistencia transaccional de pasajes y reservas en PostgreSQL
public class PasajeDAO {

    public boolean insertar(String idPasaje, String usuario, String codigoVuelo, String dniPasajero,
                            String nombrePasajero, int fila, int columna, double tarifaTotal) {
        if (idPasaje == null || codigoVuelo == null || dniPasajero == null) return false;

        String usr = (usuario != null && !usuario.trim().isEmpty()) ? usuario.trim() : "pasajero";
        String nom = (nombrePasajero != null && !nombrePasajero.trim().isEmpty()) ? nombrePasajero.trim() : "Pasajero " + dniPasajero;
        String sql = "INSERT INTO pasajes (id_pasaje, usuario, codigo_vuelo, dni_pasajero, nombre_pasajero, fila, columna, tarifa_total, estado) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'CONFIRMADO') " +
                     "ON CONFLICT (id_pasaje) DO UPDATE SET dni_pasajero=EXCLUDED.dni_pasajero, nombre_pasajero=EXCLUDED.nombre_pasajero, " +
                     "tarifa_total=EXCLUDED.tarifa_total, estado='CONFIRMADO'";
        try (Connection conexion = ConexionBD.obtenerConexion()) {
            if (conexion == null) return false;
            try (PreparedStatement ps = conexion.prepareStatement(sql)) {
                ps.setString(1, idPasaje.trim());
                ps.setString(2, usr);
                ps.setString(3, codigoVuelo.trim());
                ps.setString(4, dniPasajero.trim());
                ps.setString(5, nom);
                ps.setInt(6, fila);
                ps.setInt(7, columna);
                ps.setDouble(8, tarifaTotal);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("[PasajeDAO] Error al registrar pasaje: " + e.getMessage());
            return false;
        }
    }

    public boolean cancelarPorAsiento(String codigoVuelo, int fila, int columna) {
        if (codigoVuelo == null) return false;
        String sql = "DELETE FROM pasajes WHERE codigo_vuelo = ? AND fila = ? AND columna = ?";
        try (Connection conexion = ConexionBD.obtenerConexion()) {
            if (conexion == null) return false;
            try (PreparedStatement ps = conexion.prepareStatement(sql)) {
                ps.setString(1, codigoVuelo.trim());
                ps.setInt(2, fila);
                ps.setInt(3, columna);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("[PasajeDAO] Error al cancelar pasaje: " + e.getMessage());
            return false;
        }
    }

    public boolean vaciarTabla() {
        try (Connection conexion = ConexionBD.obtenerConexion()) {
            if (conexion == null) return false;
            try (Statement stmt = conexion.createStatement()) {
                stmt.executeUpdate("DELETE FROM pasajes");
                return true;
            }
        } catch (SQLException e) {
            return false;
        }
    }

    public int contarTodos() {
        String sql = "SELECT COUNT(*) FROM pasajes";
        try (Connection conexion = ConexionBD.obtenerConexion()) {
            if (conexion == null) return 0;
            try (Statement stmt = conexion.createStatement();
                 ResultSet rs = stmt.executeQuery(sql)) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            return 0;
        }
        return 0;
    }
}
