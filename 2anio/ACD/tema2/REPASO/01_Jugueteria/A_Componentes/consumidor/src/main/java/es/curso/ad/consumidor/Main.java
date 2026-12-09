package es.curso.ad.consumidor;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

import es.curso.ad.componente.Juguete;
import es.curso.ad.componente.RepositorioJuguetes;
import es.curso.ad.componente.RepositorioMysql;
import es.curso.ad.componente.ResumenCategoria;

public class Main {

    public static void main(String[] args) throws SQLException {
        String url = "jdbc:mysql://localhost:3307/navidad_modelo_01?connectionTimeZone=UTC";
        RepositorioJuguetes repo = new RepositorioMysql(url, "ad_user", "ad_pass");

        //1. Stock mínimo 5 y precio máximo 25 -> 14 productos
        System.out.println("----------Juguetes con stock >= 5 y precio <= 25 ----------");
        List<Juguete> disponibles = repo.juguetesDisponibles(5, new BigDecimal("25"));
        System.out.println("Total: " + disponibles.size() + " juguetes");
        for (Juguete j : disponibles) {
            System.out.println("   " + j.precio() + " € | " + j.nombre()
                    + " | stock " + j.stock() + " | categoría " + j.categoriaId());
        }

        //2. Stock mínimo 100 -> Lista vacía
        System.out.println("\n=== Juguetes con stock >= 100 y precio <= 25 ===");
        System.out.println("Resultado: " + repo.juguetesDisponibles(100, new BigDecimal("25")));

        // 3. Precio máximo negativo -> rechazado antes de consultar MySQL
        System.out.println("\n=== Precio máximo negativo ===");
        try {
            repo.juguetesDisponibles(5, new BigDecimal("-1"));
            System.out.println("ERROR: se ha aceptado un precio negativo");
        } catch (IllegalArgumentException e) {
            System.out.println("Rechazado -> " + e.getMessage());
        }

        // 4. Resumen por categoría -> Construcción 5, Peluches 5, Puzzles 0
        System.out.println("\n=== Juguetes por categoría ===");
        for (ResumenCategoria r : repo.resumenCategorias()) {
            System.out.println("   " + r.nombre() + ": " + r.totalJuguetes());
        }
    }
}
