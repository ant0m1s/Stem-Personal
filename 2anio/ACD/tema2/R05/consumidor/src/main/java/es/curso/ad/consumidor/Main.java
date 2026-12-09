package es.curso.ad.consumidor;

import java.math.BigDecimal;
import java.sql.SQLException;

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
            // ===== R05 · Ejercicio 4: ejecutar las pruebas del ejercicio 3 =====

        } catch (SQLException e) {
            System.err.println("Error SQL [" + e.getSQLState() + ", " + e.getErrorCode() + "]: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.err.println("Dato no válido: " + e.getMessage());
        }
    }
}
