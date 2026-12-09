package es.curso.ad.navidad02b;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

public class TallerDao {
    private Connection abrir() throws SQLException {
        return Conexion.abrir();
    }

    // ===== 1. CRUD de talleres =====

    // Plantilla C: INSERT con ID generado (puesto_id y el resto quedan por defecto)
    public int crearTaller(String nombre, int plazasLibres) throws SQLException {
        validarNombre(nombre);
        if (plazasLibres < 0) {
            throw new IllegalArgumentException("Las plazas no pueden ser negativas");
        }
        String sql = "INSERT INTO taller(nombre, plazas_libres) VALUES (?, ?)";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, nombre.trim());
            st.setInt(2, plazasLibres);
            st.executeUpdate();
            try (ResultSet claves = st.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getInt(1);
                }
                throw new SQLException("No se ha generado el ID del taller");
            }
        }
    }

    // Plantilla A: lista ordenada por ID
    public List<Taller> listarTalleres() throws SQLException {
        List<Taller> resultado = new ArrayList<>();
        String sql = "SELECT id, nombre, plazas_libres FROM taller ORDER BY id";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql);
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                resultado.add(leerTaller(rs));
            }
        }
        return resultado;
    }

    // Plantilla B: una fila por clave
    public Optional<Taller> buscarTaller(int id) throws SQLException {
        String sql = "SELECT id, nombre, plazas_libres FROM taller WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(leerTaller(rs));
                }
            }
        }
        return Optional.empty();
    }

    // Plantilla D: UPDATE con filas afectadas
    public boolean cambiarNombre(int id, String nombre) throws SQLException {
        validarNombre(nombre);
        String sql = "UPDATE taller SET nombre = ? WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setString(1, nombre.trim());
            st.setInt(2, id);
            return st.executeUpdate() == 1;
        }
    }

    // Plantilla D: DELETE. Si tiene reservas, la FK lanza SQLException 1451.
    public boolean borrarTaller(int id) throws SQLException {
        String sql = "DELETE FROM taller WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            return st.executeUpdate() == 1;
        }
    }

    // ===== 2. Cambiar una reserva de taller (plantilla F2) =====
    public boolean trasladarReserva(int reservaId, int tallerDestinoId) throws SQLException {
        try (Connection con = abrir()) {
            con.setAutoCommit(false);
            try {
                // 1. Leer el taller de origen de la reserva
                int origenId;
                try (PreparedStatement st = con.prepareStatement(
                        "SELECT taller_id FROM reserva WHERE id = ? FOR UPDATE")) {
                    st.setInt(1, reservaId);
                    try (ResultSet rs = st.executeQuery()) {
                        if (!rs.next()) {
                            con.rollback();        // no existe la reserva: false sin modificar nada
                            return false;
                        }
                        origenId = rs.getInt("taller_id");
                    }
                }
                if (origenId == tallerDestinoId) {
                    con.rollback();                // mismo taller: false sin modificar nada
                    return false;
                }

                // 2. Ocupar una plaza en el destino, solo si le quedan
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE taller SET plazas_libres = plazas_libres - 1 WHERE id = ? AND plazas_libres > 0")) {
                    st.setInt(1, tallerDestinoId);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("El taller " + tallerDestinoId + " no existe o no tiene plazas libres");
                    }
                }

                // 3. Liberar la plaza en el origen
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE taller SET plazas_libres = plazas_libres + 1 WHERE id = ?")) {
                    st.setInt(1, origenId);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("No se ha podido liberar la plaza del taller " + origenId);
                    }
                }

                // 4. Cambiar el taller de la reserva (el UNIQUE puede lanzar 1062)
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE reserva SET taller_id = ? WHERE id = ?")) {
                    st.setInt(1, tallerDestinoId);
                    st.setInt(2, reservaId);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("No se ha podido modificar la reserva " + reservaId);
                    }
                }

                con.commit();
                return true;
            } catch (SQLException e) {
                con.rollback();                    // deshace las plazas ya modificadas
                throw e;
            }
        }
    }

    // Plantilla B: para comprobar el cambio de taller
    public Optional<Reserva> buscarReserva(int id) throws SQLException {
        String sql = "SELECT id, taller_id, participante_id FROM reserva WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new Reserva(
                            rs.getInt("id"),
                            rs.getInt("taller_id"),
                            rs.getInt("participante_id")));
                }
            }
        }
        return Optional.empty();
    }

    // ===== 3. Procedimiento almacenado (plantilla G) =====
    public int contarReservasTaller(int tallerId) throws SQLException {
        try (Connection con = abrir();
             CallableStatement cs = con.prepareCall("{CALL contar_reservas_taller(?, ?)}")) {
            cs.setInt(1, tallerId);
            cs.registerOutParameter(2, Types.INTEGER);
            cs.execute();
            return cs.getInt(2);
        }
    }

    // ===== Auxiliares privados =====
    private Taller leerTaller(ResultSet rs) throws SQLException {
        return new Taller(
                rs.getInt("id"),
                rs.getString("nombre"),
                rs.getInt("plazas_libres"));
    }

    private void validarNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }
    }
}
