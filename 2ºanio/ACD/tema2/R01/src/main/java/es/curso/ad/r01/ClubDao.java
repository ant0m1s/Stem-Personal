package es.curso.ad.r01;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ClubDao {

    public int insertar(String nombre, String ciudad,
            BigDecimal presupuesto) throws SQLException {
        String sql = "INSERT INTO club(nombre, ciudad, presupuesto) VALUES (?, ?, ?)";
        try (Connection conexion = Conexion.abrir(); PreparedStatement sentencia = conexion.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {
            sentencia.setString(1, nombre);
            sentencia.setString(2, ciudad);
            sentencia.setBigDecimal(3, presupuesto);
            sentencia.executeUpdate();
            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getInt(1);
                }
                throw new SQLException("No se ha generado el ID del club");
            }
        }
    }

    public List<Club> listar() throws SQLException {
        String sql = "SELECT id, nombre, ciudad, presupuesto FROM club ORDER BY id";
        List<Club> clubes = new ArrayList<>();
        try (Connection conexion = Conexion.abrir(); PreparedStatement sentencia = conexion.prepareStatement(sql); ResultSet filas = sentencia.executeQuery()) {
            while (filas.next()) {
                clubes.add(leerClub(filas));
            }
        }
        return clubes;
    }

    public Optional<Club> buscar(int id) throws SQLException {
        String sql = "SELECT id, nombre, ciudad, presupuesto FROM club WHERE id = ?";
        try (Connection conexion = Conexion.abrir(); PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setInt(1, id);
            try (ResultSet filas = sentencia.executeQuery()) {
                if (filas.next()) {
                    return Optional.of(leerClub(filas));
                }
            }
        }
        return Optional.empty();
    }

    public boolean cambiarCiudad(int id, String ciudad) throws SQLException {
        String sql = "UPDATE club SET ciudad = ? WHERE id = ?";
        try (Connection conexion = Conexion.abrir(); PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, ciudad);
            sentencia.setInt(2, id);
            return sentencia.executeUpdate() == 1;
        }
    }

    public boolean borrar(int id) throws SQLException {
        String sql = "DELETE FROM club WHERE id = ?";
        try (Connection conexion = Conexion.abrir(); PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setInt(1, id);
            return sentencia.executeUpdate() == 1;
        }
    }

    private Club leerClub(ResultSet filas) throws SQLException {
        return new Club(
                filas.getInt("id"),
                filas.getString("nombre"),
                filas.getString("ciudad"),
                filas.getBigDecimal("presupuesto"));
    }

    // R01.1: consulta parametrizada, sin mostrar mensajes ni usar Scanner.
    public List<Club> listarPorCiudad(String ciudad) throws SQLException {
        List<Club> resultado = new ArrayList<>();

        // ? es un parámetro: MYSQL recibe la ciudad como dato, no como SQL
        String sql = "select id, nombre, ciudad, presupuesto from club "
                + "where ciudad = ? order by nombre";

        //try-with-resources: cierra Connection y PreparedStatement al salir, aunque haya una excepción
        try (Connection conexion = Conexion.abrir(); PreparedStatement sentencia = conexion.prepareStatement(sql)) {

            sentencia.setString(1, ciudad); // rellena el primer ? (empiezan en 1)

            try (ResultSet filas = sentencia.executeQuery()) {
                while (filas.next()) {                  // recorre fila a fila
                    resultado.add(leerClub(filas));     //reutiliza el método privada
                }
            }
        }
        return resultado;
    }

    // R01.2: INSERTAR JUGADOR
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
    // R01.3: LEFT JOIN incluye clubes que tienen cero jugadores.
    // R01.4: la FK de MySQL sigue siendo la última garantía.
    // R01.5: aritmética decimal en MySQL, no en una lista Java.
}
