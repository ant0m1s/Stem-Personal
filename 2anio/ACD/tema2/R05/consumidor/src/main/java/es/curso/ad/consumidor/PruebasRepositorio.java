package es.curso.ad.consumidor;

import es.curso.ad.componente.*;
import java.sql.SQLException;

// R05 · Ejercicio 3: pruebas que lanzan AssertionError si algo no es lo esperado.
// No accede a MySQL directamente: solo usa el RepositorioClubes que recibe.
public class PruebasRepositorio {

    public static void ejecutar(RepositorioClubes repo) throws SQLException {
        // TODO 1. Alta correcta: club con 3 jugadores y nombre único
        //         -> comprobar con buscar(id) y listarPlantilla(id)

        // TODO 2. Rollback: club con dorsales repetidos (2.º y 3.º)
        //         -> debe lanzar SQLException 1062 y el club NO debe aparecer en listar()
    }

    private static void comprobar(boolean condicion, String mensaje) {
        if (!condicion) {
            throw new AssertionError(mensaje);
        }
    }
}
