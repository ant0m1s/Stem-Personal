package es.curso.ad.r01;

import java.sql.SQLException;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        ClubDao clubes = new ClubDao();
        try {
            System.out.println("Clubes: " + clubes.listar());

            System.out.println("\n Ejercicio 1: listarPorCiudad");
            mostrarCiudad(clubes, "Granada");
            mostrarCiudad(clubes, "Ciudad Inventada");
            mostrarCiudad(clubes, "L'Escala");

        } catch (java.sql.SQLException e) {
            System.err.println("Error SQL [" + e.getSQLState() + "]: " + e.getMessage());
        }
    }

    //Métpdp auxiliar para imprimir R01.1
    private static void mostrarCiudad(ClubDao clubes, String ciudad) throws SQLException {
        List<Club> lista = clubes.listarPorCiudad(ciudad);
        System.out.println("Ciudad\" " + ciudad + "\" -> " + lista.size() + " club(es)");
        for (Club c : lista) {
            System.out.println("  " + c.id() + " | " + c.nombre() + " | " + c.presupuesto() + "\n");
        }
    }
}