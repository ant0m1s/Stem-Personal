package es.curso.ad.consumidor;

import es.curso.ad.componente.*;
import java.sql.SQLException;

public class Main {
    public static void main(String[] args) {
        String url = "jdbc:mysql://localhost:3307/ad_ud2?connectionTimeZone=UTC";
        // Variable del tipo de la INTERFAZ, objeto de la implementación
        RepositorioClubes repo = new RepositorioMysql(url, "ad_user", "ad_pass");
        try {
            System.out.println("Clubes: " + repo.listar());
            System.out.println("Club con ID 2: " + repo.buscar(2).orElse(null));

            // ===== R05 · Ejercicio 4: llamadas a las operaciones del ejercicio 1 =====

            // ===== R05 · Ejercicio 4: ejecutar las pruebas del ejercicio 3 =====

        } catch (SQLException e) {
            System.err.println("Error SQL [" + e.getSQLState() + ", " + e.getErrorCode() + "]: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.err.println("Dato no válido: " + e.getMessage());
        }
    }
}
