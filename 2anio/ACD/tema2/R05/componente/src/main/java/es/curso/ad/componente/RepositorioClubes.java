package es.curso.ad.componente;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

// QUÉ operaciones ofrece el componente (solo firmas, terminadas en ;)
public interface RepositorioClubes {
    List<Club> listar() throws SQLException;
    Optional<Club> buscar(int id) throws SQLException;

    // ===== R05 · Ejercicio 1 =====
    // TODO clubesPorPresupuesto(BigDecimal minimo, BigDecimal maximo)
    // TODO listarPlantilla(int clubId)
    // TODO historialMovimientos(int clubId)

    // ===== R05 · Ejercicio 2 =====
    // TODO registrarClubConPlantilla(String nombre, String ciudad,
    //                                BigDecimal presupuesto, List<AltaJugador> plantilla)
}
