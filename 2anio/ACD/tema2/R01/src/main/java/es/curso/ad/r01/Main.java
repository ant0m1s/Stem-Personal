package es.curso.ad.r01;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

public class Main {

    public static void main(String[] args) {
        ClubDao clubes = new ClubDao();
        JugadorDao jugadores = new JugadorDao();

        try {
            System.out.println("Clubes: " + clubes.listar());

            //R01- Ej1
            System.out.println("\nEjercicio 1: listarPorCiudad");
            mostrarCiudad(clubes, "Granada");
            mostrarCiudad(clubes, "Ciudad Inventada");
            mostrarCiudad(clubes, "L'Escala");
            //R01- Ej2
            System.out.println("\nEjercicio 2: insertarJugador");
            probarEjerciocio2(clubes, jugadores);

            //R01- Ej3
            System.out.println("\nEjercicio 3: Resumen por club");
            probarEjerciocio3(clubes);

            System.out.println("\nEjercicio 4: Baja controlada");
            probarEjercicio4(clubes, jugadores);

            System.out.println("\nEjercicio 5: Aumentar Presupuesto");
            probarEjercicio5(clubes);
        } catch (SQLException e) {
            System.err.println("Error SQL [" + e.getSQLState() + "]: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.err.println("Dato no válido: " + e.getMessage());
        }
    }

    //Método auxiliar para imprimir R01.1
    private static void mostrarCiudad(ClubDao clubes, String ciudad) throws SQLException {
        List<Club> lista = clubes.listarPorCiudad(ciudad);
        System.out.println("Ciudad\" " + ciudad + "\" -> " + lista.size() + " club(es)");
        for (Club c : lista) {
            System.out.println("  " + c.id() + " | " + c.nombre() + " | " + c.presupuesto() + "\n");
        }
    }

    private static void probarEjerciocio2(ClubDao clubes, JugadorDao jugadores) throws SQLException {
        Integer clubTemporal = null;
        Integer jugadorTemporal = null;
        try {
            //Club temporal con nombre único
            clubTemporal = clubes.insertar("Prueba R01" + System.nanoTime(), "Granada", new BigDecimal("0.00"));
            System.out.println("Club temporal creado con ID" + clubTemporal);

            //Caso 1: alta correcta
            jugadorTemporal = jugadores.insertarJugador("Jugador Prueba", 7, clubTemporal);
            System.out.println("Alta correcta -> jugador creado con ID " + jugadorTemporal);

            //Caso 2: dorsal repetido en el mismo club
            try {
                jugadores.insertarJugador("Otro jugador", 7, clubTemporal);
                System.out.println("Error: Se ha permitido un dorsal repetido");
            } catch (SQLException e) {
                System.out.println("EXCEPTION: Dorsal repetido");
            }

            //Caso 3: club inexistente
            try {
                jugadores.insertarJugador("Sin Club", 10, 99999);
                System.out.println("Error: se ha permitido un club inexistente");
            } catch (SQLException e) {
                System.out.println("EXCEPTION: Club inexistente rechado");
            }

            //Extra: Capa extra en Java
            try {
                jugadores.insertarJugador(" ", -3, clubTemporal);
            } catch (IllegalArgumentException e) {
                System.out.println("Datos inválidos rechazados");
            }

        } finally {
            if (jugadorTemporal != null) {
                jugadores.borrarJugador(jugadorTemporal);
            }
            if (clubTemporal != null) {
                clubes.borrar(clubTemporal);
            }
            System.out.println("Datos de prueba eliminados");
        }
    }

    private static void probarEjerciocio3(ClubDao clubes) throws SQLException {
        Integer clubVacio = null;
        try {
            System.out.println("Resumen actual: ");
            for (ResumenClub r : clubes.resumenes()) {
                System.out.println("  " + r.id() + " | " + r.nombre() + " | jugadores: " + r.totalJugadores());
            }

            clubVacio = clubes.insertar("Prueba R01 vacío " + System.nanoTime(),
                    "Granada", new BigDecimal("0.00"));
            final int idVacio = clubVacio;   // las lambdas necesitan una variable final

            ResumenClub resumenVacio = clubes.resumenes().stream()
                    .filter(r -> r.id() == idVacio)
                    .findFirst()
                    .orElseThrow();   // si no apareciera, el LEFT JOIN estaría mal

            System.out.println("Club vacío creado (ID " + idVacio + ") -> "
                    + "totalJugadores = " + resumenVacio.totalJugadores());
        } finally {
            if (clubVacio != null) {
                clubes.borrar(clubVacio);   // sin jugadores: se puede borrar

            }
            System.out.println("Club vacío eliminado");
        }
    }

    private static void probarEjercicio4(ClubDao clubes, JugadorDao jugadores) throws SQLException {
        Integer clubConJugador = null;
        Integer jugadorTemporal = null;
        try {
            // Caso 1: ID inexistente -> false (0 filas afectadas)
            System.out.println("Borrar ID 99999 (no existe): " + clubes.borrarControlado(99999));

            // Caso 2: club con jugadores -> la FK lo impide
            // Usamos un club TEMPORAL con un jugador, para no arriesgar los datos reales
            clubConJugador = clubes.insertar("Prueba R01 con jugador " + System.nanoTime(),
                    "Granada", new BigDecimal("0.00"));
            jugadorTemporal = jugadores.insertarJugador("Jugador Prueba", 9, clubConJugador);
            try {
                clubes.borrarControlado(clubConJugador);
                System.out.println("ERROR: se ha borrado un club con jugadores");
            } catch (SQLException e) {
                System.out.println("Club con jugadores NO borrado -> " + e.getMessage());
                System.out.println("   SQLState=" + e.getSQLState() + ", código=" + e.getErrorCode());
                System.out.println("   Error original de MySQL: " + e.getCause().getMessage());
            }

            // Caso 3: club nuevo vacío -> se borra
            int clubVacio = clubes.insertar("Prueba R01 vacío " + System.nanoTime(),
                    "Granada", new BigDecimal("0.00"));
            System.out.println("Borrar club vacío (ID " + clubVacio + "): "
                    + clubes.borrarControlado(clubVacio));
        } finally {
            // Limpieza en orden: hijo (jugador) y luego padre (club)
            if (jugadorTemporal != null) {
                jugadores.borrarJugador(jugadorTemporal);
            }
            if (clubConJugador != null) {
                clubes.borrarControlado(clubConJugador);
            }
            System.out.println("Datos de prueba eliminados");
        }
    }

    private static void probarEjercicio5(ClubDao clubes) throws SQLException {
        Integer clubTemporal = null;
        try {
            // Caso 1: importe cero o negativo -> rechazado en Java
            try {
                clubes.aumentarPresupuesto(1, BigDecimal.ZERO);
                System.out.println("Error: se ha aceptado  cantidad 0");
            } catch (IllegalArgumentException e) {
                System.out.println("Cantidad 0 rechazada -> " + e.getMessage());
            }
            try {
                clubes.aumentarPresupuesto(1, new BigDecimal("-50.00"));
                System.out.println("Error: se ha aceptado cantidad negativa");
            } catch (IllegalArgumentException e) {
                System.out.println("Cantidad negativa rechazada -> " + e.getMessage());
            }

            // Caso 2: club inexistente -> false (0 filas afectadas)
            System.out.println("Aumentar club 9999 (no existe): " + clubes.aumentarPresupuesto(9999, new BigDecimal("10.00")));

            // Caso 3: decimal exacto, sobre un club TEMPORAL (no tocamos presupuestos reales)
            clubTemporal = clubes.insertar("Prueba R01 presupuesto " + System.nanoTime(),
                    "Granada", new BigDecimal("10.50"));
            boolean actualizado = clubes.aumentarPresupuesto(clubTemporal, new BigDecimal("0.25"));
            BigDecimal resultado = clubes.buscar(clubTemporal).orElseThrow().presupuesto();
            BigDecimal esperado = new BigDecimal("10.75");

            System.out.println("Club temporal (ID " + clubTemporal + "): 10.50 + 0.25 = "
                    + resultado + " (actualizado: " + actualizado + ")");
            System.out.println("¿Es exactamente 10.75? " + (resultado.compareTo(esperado) == 0));

            // Extra: comparación con double
            System.out.println("Con double: 0.1 + 0.2 = " + (0.1 + 0.2) + "  <- por eso usamos BigDecimal");

            // Extra: más de 2 decimales -> rechazado
            try {
                clubes.aumentarPresupuesto(clubTemporal, new BigDecimal("0.255"));
            } catch (IllegalArgumentException e) {
                System.out.println("Tres decimales rechazados -> " + e.getMessage());
            }

        } finally {
            if (clubTemporal != null) {
                clubes.borrar(clubTemporal);
            }
            System.out.println("Datos de prueba eliminados");
        }
    }

}
