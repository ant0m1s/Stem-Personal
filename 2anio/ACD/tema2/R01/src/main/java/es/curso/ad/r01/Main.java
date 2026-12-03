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
        } catch (java.sql.SQLException e) {
            System.err.println("Error SQL [" + e.getSQLState() + "]: " + e.getMessage());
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
            clubTemporal = clubes.insertar("Prueba R01" + System.nanoTime(), "Granada", new BigDecimal(0.00));
            System.out.println("Club temporal creado con ID" + clubTemporal);

            //Caso 1: alta correcta
            jugadorTemporal = jugadores.insertarJugador("Jugador Prueba", 7, clubTemporal);
            System.out.println("Alta correcta -> jugador creado con ID " + jugadorTemporal);

            //Caso 2: dorsal repetido en el mismo club
            try {
                jugadores.insertarJugador("Otro jugador", 7, clubTemporal);
                System.out.println("Error: Se ha permitido un dorsal repetido");
            } catch (Exception e) {
                System.out.println("EXCEPTION: Dorsal repetido");
            }

            //Caso 3: club inexistente
            try {
                jugadores.insertarJugador("Sin Club", 10, 99999);
                System.out.println("Error: se ha permitido un club inexistente");
            } catch (Exception e) {
                System.out.println("EXCEPTION: Club inexistente rechado");
            }

            //Extra: Capa extra en Java
            try {
                jugadores.insertarJugador(" ", -3, clubTemporal);
            } catch (Exception e) {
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
            if (clubVacio != null) clubes.borrar(clubVacio);   // sin jugadores: se puede borrar
            System.out.println("Club vacío eliminado");
        }
    }
}
