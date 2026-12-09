package es.curso.ad.consumidor;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

import es.curso.ad.componente.AltaJugador;
import es.curso.ad.componente.Club;
import es.curso.ad.componente.Jugador;
import es.curso.ad.componente.RepositorioClubes;

// R05 · Ejercicio 3: pruebas que lanzan AssertionError si algo no es lo esperado.
// No accede a MySQL directamente: solo usa el RepositorioClubes que recibe.
public class PruebasRepositorio {

    public static void ejecutar(RepositorioClubes repo) throws SQLException {
        String nombre = "Club prueba " + System.nanoTime();
        BigDecimal presupuesto = new BigDecimal("123.45");
        int id = repo.registrarClubConPlantilla(nombre, "Granada", presupuesto, List.of(new AltaJugador("Ana", 8), new AltaJugador("Luis", 3), new AltaJugador("Eva", 10)));

        Club club = repo.buscar(id).orElseThrow(() -> new AssertionError("Club no encontrado"));
        comprobar(club.nombre().equals(nombre), "Nombre incorrecto");
        comprobar(club.presupuesto().compareTo(presupuesto) == 0, "Presupuesto incorrecto");
        List<Jugador> plantilla = repo.listarPlantilla(id);
        comprobar(plantilla.size() == 3, "Debe haber 3 elementos");
        for (Jugador j : plantilla) {
            comprobar(j.clubId() == id, "El jugador " + j.nombre() + " tiene un club_id incorrecto");
        }
        comprobar(plantilla.get(0).dorsal() == 3
                && plantilla.get(1).dorsal() == 8
                && plantilla.get(2).dorsal() == 10, "Orden de dorsales incorrecto");

        String nombreFallido = "Club rollback " + System.nanoTime();
        boolean fallo = false;
        try {
            repo.registrarClubConPlantilla(nombreFallido, "Granada", presupuesto,
                    List.of(new AltaJugador("Uno", 1), new AltaJugador("Dos", 2), new AltaJugador("Tres", 2)));

        } catch (SQLException e) {
            if (e.getErrorCode() != 1062) {
                throw e;
            }
            fallo = true;
        }
        comprobar(fallo, "Debería haber saltado SQLException 1062");

        for (Club c : repo.listar()) {
            comprobar(!c.nombre().equals(nombreFallido), "El club no debería existir");
        }

    }

    private static void comprobar(boolean condicion, String mensaje) {
        if (!condicion) {
            throw new AssertionError(mensaje);
        }
    }
}
