package es.curso.ad.componente;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// CÓMO se hacen las operaciones con MySQL (implementa la interfaz)
public class RepositorioMysql implements RepositorioClubes {

    private final String url;
    private final String usuario;
    private final String clave;

    public RepositorioMysql(String url, String usuario, String clave) {
        this.url = url;
        this.usuario = usuario;
        this.clave = clave;
    }

    @Override
    public List<Club> listar() throws SQLException {
        List<Club> resultado = new ArrayList<>();
        try (Connection con = DriverManager.getConnection(url, usuario, clave); PreparedStatement st = con.prepareStatement(
                "SELECT id, nombre, ciudad, presupuesto FROM club ORDER BY id"); ResultSet filas = st.executeQuery()) {
            while (filas.next()) {
                resultado.add(construir(filas));
            }
        }
        return resultado;
    }

    @Override
    public Optional<Club> buscar(int id) throws SQLException {
        try (Connection con = DriverManager.getConnection(url, usuario, clave); PreparedStatement st = con.prepareStatement(
                "SELECT id, nombre, ciudad, presupuesto FROM club WHERE id = ?")) {
            st.setInt(1, id);
            try (ResultSet filas = st.executeQuery()) {
                if (filas.next()) {
                    return Optional.of(construir(filas));
                }
            }
        }
        return Optional.empty();
    }

    // Convierte la fila actual en un Club (R05 · 1a: añade aquí el presupuesto)
    private Club construir(ResultSet filas) throws SQLException {
        return new Club(filas.getInt("id"),
                filas.getString("nombre"), filas.getString("ciudad"), filas.getBigDecimal("presupuesto"));
    }

    // ===== R05 · Ejercicio 1: clubesPorPresupuesto, listarPlantilla, historialMovimientos =====
    @Override
    public List<Club> clubesPorPresupuesto(BigDecimal minimo, BigDecimal maximo) throws SQLException {
        if (minimo == null || maximo == null
                || minimo.signum() < 0 || maximo.signum() < 0
                || minimo.compareTo(maximo) > 0) {
            throw new IllegalArgumentException("Rango no válido");
        }

        List<Club> resultado = new ArrayList<>();
        String sql = "SELECT id, nombre, ciudad, presupuesto FROM club "
                + "WHERE presupuesto between ? and ? ORDER BY presupuesto desc, nombre";
        try (Connection con = DriverManager.getConnection(url, usuario, clave); PreparedStatement st = con.prepareStatement(sql)) {
            st.setBigDecimal(1, minimo);
            st.setBigDecimal(2, maximo);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    resultado.add(construir(rs));
                }
            }
        }
        return resultado;
    }

    @Override
    public List<Jugador> listarPlantilla(int clubId) throws SQLException {
        List<Jugador> resultado = new ArrayList<>();
        String sql = "SELECT id, nombre, dorsal, club_id FROM jugador "
                + "WHERE club_id = ? ORDER BY dorsal";
        try (Connection con = DriverManager.getConnection(url, usuario, clave); PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, clubId);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    resultado.add(new Jugador(
                            rs.getInt("id"),
                            rs.getString("nombre"),
                            rs.getInt("dorsal"),
                            rs.getInt("club_id")
                    ));
                }
            }
        }
        return resultado;
    }

    @Override
    public List<MovimientoClub> historialMovimientos(int clubId) throws SQLException {
        List<MovimientoClub> resultado = new ArrayList<>();
        String sql = "select m.id, o.nombre as origen, d.nombre as destino, m.importe "
                + "from movimiento m "
                + "join club o on m.club_origen_id = o.id "
                + "join club d on m.club_destino_id = d.id "
                + "where m.club_origen_id = ? or m.club_destino_id = ? "
                + "order by m.id desc";
        try (Connection con = DriverManager.getConnection(url, usuario, clave); PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, clubId);
            st.setInt(2, clubId);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    resultado.add(new MovimientoClub(
                            rs.getLong("id"),
                            rs.getString("origen"),
                            rs.getString("destino"),
                            rs.getBigDecimal("importe")));
                }
            }
        }
        return resultado;
    }

    // ===== R05 · Ejercicio 2: registrarClubConPlantilla (transacción) =====
    @Override
    public int registrarClubConPlantilla(String nombre, String ciudad, BigDecimal presupuesto,
            List<AltaJugador> plantilla) throws SQLException {

        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }
        if (ciudad == null || ciudad.isBlank()) {
            throw new IllegalArgumentException("La ciudad no puede estar vacía");
        }
        if (presupuesto == null || presupuesto.signum() < 0
                || presupuesto.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Presupuesto no válido");
        }
        if (plantilla == null || plantilla.isEmpty()) {
            throw new IllegalArgumentException("La plantilla no puede estar vacía");
        }
        for (AltaJugador j : plantilla) {
            if (j == null || j.nombre() == null || j.nombre().isBlank() || j.dorsal() <= 0) {
                throw new IllegalArgumentException("Jugador no válido: " + j);
            }
        }

        String sqlPadre = "INSERT INTO club(nombre, ciudad, presupuesto) VALUES (?, ?, ?)";
        String sqlHijo = "INSERT INTO jugador(nombre, dorsal, club_id) VALUES (?, ?, ?)";

        try (Connection con = DriverManager.getConnection(url, usuario, clave)) {
            con.setAutoCommit(false);
            try {
                int idPadre;
                try (PreparedStatement st = con.prepareStatement(sqlPadre, Statement.RETURN_GENERATED_KEYS)) {
                    st.setString(1, nombre.trim());
                    st.setString(2, ciudad.trim());
                    st.setBigDecimal(3, presupuesto);
                    st.executeUpdate();
                    try (ResultSet claves = st.getGeneratedKeys()) {
                        if (!claves.next()) {
                            throw new SQLException("No se ha obtenido el ID del club");
                        }
                        idPadre = claves.getInt(1);
                    }
                }
                try (PreparedStatement st = con.prepareStatement(sqlHijo)) {
                    for (AltaJugador j : plantilla) {
                        st.setString(1, j.nombre().trim());
                        st.setInt(2, j.dorsal());
                        st.setInt(3, idPadre);
                        st.executeUpdate();
                    }
                }
                con.commit();
                return idPadre;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }
}
