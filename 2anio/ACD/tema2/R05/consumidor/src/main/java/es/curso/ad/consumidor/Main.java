package es.curso.ad.consumidor;

import java.math.BigDecimal;
import java.sql.SQLException;

import es.curso.ad.componente.AltaJugador;
import es.curso.ad.componente.RepositorioClubes;
import es.curso.ad.componente.RepositorioMysql;

public class Main {

    public static void main(String[] args) {
        String url = "jdbc:mysql://localhost:3307/ad_ud2?connectionTimeZone=UTC";
        // Variable del tipo de la INTERFAZ, objeto de la implementación
        RepositorioClubes repo = new RepositorioMysql(url, "ad_user", "ad_pass");
        try {
            System.out.println("Clubes: " + repo.listar());
            System.out.println("Club con ID 2: " + repo.buscar(2).orElse(null));

            // ===== R05 · Ejercicio 4: llamadas a las operaciones del ejercicio 1 =====
            //clubesPorPresupuesto()
            System.out.println("\n=== 1b: clubesPorPresupuesto ===");
            System.out.println("Entre 1000 y 2500: "
                    + repo.clubesPorPresupuesto(new BigDecimal("1000"), new BigDecimal("2500")));
            System.out.println("Entre 3000 y 5000: "
                    + repo.clubesPorPresupuesto(new BigDecimal("3000"), new BigDecimal("5000")));
            try {
                repo.clubesPorPresupuesto(BigDecimal.TEN, BigDecimal.ZERO);
                System.out.println("ERROR: se ha aceptado un rango inválido");
            } catch (IllegalArgumentException e) {
                System.out.println("Rango inválido rechazado -> " + e.getMessage());
            }
            //listarPlantilla()
            System.out.println("\n=== 1c: listarPlantilla ===");
            System.out.println("Plantilla del club 1 (con jugadores): " + repo.listarPlantilla(1));
            System.out.println("Plantilla del club 3 (sin jugadores): " + repo.listarPlantilla(3));

            //historialMovimientos()
            System.out.println("\n=== 1d: historialMovimientos ===");
            System.out.println("Movimientos del club 1 (entrada y salida): " + repo.historialMovimientos(1));
            System.out.println("Movimientos del club 3 (sin movimientos): " + repo.historialMovimientos(3));

            System.out.println("\n=== 2: registrarClubConPlantilla ===");
            // Caso correcto: club con 3 jugadores
            String nombreOk = "Club prueba " + System.nanoTime();
            int idNuevo = repo.registrarClubConPlantilla(nombreOk, "Granada", new BigDecimal("100.00"),
                    java.util.List.of(new AltaJugador("Ana", 8), new AltaJugador("Luis", 3), new AltaJugador("Eva", 10)));
            System.out.println("Club creado con ID " + idNuevo + ": " + repo.buscar(idNuevo).orElse(null));
            System.out.println("Su plantilla: " + repo.listarPlantilla(idNuevo));

            // Caso con fallo: el 2.º y el 3.º tienen el mismo dorsal -> rollback
            String nombreMal = "Club rollback " + System.nanoTime();
            try {
                repo.registrarClubConPlantilla(nombreMal, "Granada", new BigDecimal("100.00"),
                        java.util.List.of(new AltaJugador("Uno", 1), new AltaJugador("Dos", 2), new AltaJugador("Tres", 2)));
                System.out.println("ERROR: se ha permitido un dorsal repetido");
            } catch (java.sql.SQLException e) {
                System.out.println("Dorsal repetido -> código " + e.getErrorCode() + ", se hace rollback");
            }
            boolean existe = repo.listar().stream().anyMatch(c -> c.nombre().equals(nombreMal));
            System.out.println("¿Se ha guardado el club fallido? " + existe);
            // ===== R05 · Ejercicio 4: ejecutar las pruebas del ejercicio 3 =====
            PruebasRepositorio.ejecutar(repo);
            System.out.println("\nPruebas superadas: alta de plantilla, club_id, orden y rollback.");
        } catch (SQLException e) {
            System.err.println("Error SQL [" + e.getSQLState() + ", " + e.getErrorCode() + "]: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.err.println("Dato no válido: " + e.getMessage());
        }
    }
}
