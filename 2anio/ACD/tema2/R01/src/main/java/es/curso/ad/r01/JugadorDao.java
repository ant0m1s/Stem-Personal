package es.curso.ad.r01;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class JugadorDao {

    // R01.2: INSERTAR JUGADOR// R01.2: INSERTAR JUGADOR
    public int insertarJugador(String nombre, int dorsal, int clubId) throws SQLException {
        // Validación previa de datos
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del jugador es obligotorio");
        }
        if (dorsal <= 0) {
            throw new IllegalArgumentException("El dorsal debe ser positivo");
        }

        String sql = "insert into jugador(nombre, dorsal, club_id) values (?, ?, ?)";

        //Return_Generated_keys: pide al driver que devuelva el id creado
        try (Connection conexion = Conexion.abrir(); PreparedStatement sentencia = conexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            sentencia.setString(1, nombre.trim());
            sentencia.setInt(2, dorsal);
            sentencia.setInt(3, clubId);
            sentencia.executeUpdate(); //aquí salta la SQLException si falla la FK o el UNIQUE
            //GetGeneratedKeys:. Recupera las primary keys creadas por driver

            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getInt(1); //primera (única) columna: el id
                }
                throw new SQLException("No se ha generado el ID del jugador");
            }
        }
    }

    public boolean borrarJugador(int id) throws SQLException {
        String sql = "delete from jugador where id = ?";
        try (Connection conexion = Conexion.abrir(); PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setInt(1, id);
            return sentencia.executeUpdate() == 1;
        }
    }
}
