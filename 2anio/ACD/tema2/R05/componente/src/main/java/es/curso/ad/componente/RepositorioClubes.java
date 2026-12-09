package es.curso.ad.componente;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

// QUÉ operaciones ofrece el componente (solo firmas, terminadas en ;)
public interface RepositorioClubes {

    List<Club> listar() throws SQLException;

    Optional<Club> buscar(int id) throws SQLException;

    // ===== R05 · Ejercicio 1 =====
    List<Club> clubesPorPresupuesto(BigDecimal minimo, BigDecimal maximo) throws SQLException;
    List<Jugador> listarPlantilla(int clubId) throws SQLException;
    List<MovimientoClub> historialMovimientos(int clubId) throws SQLException;

    // ===== R05 · Ejercicio 2 =====
    int registrarClubConPlantilla(String nombre, String ciudad, BigDecimal presupuesto, List<AltaJugador> plantilla) throws SQLException;
    //                                BigDecimal presupuesto, List<AltaJugador> plantilla)
}
