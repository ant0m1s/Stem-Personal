package es.curso.ad.r01;

public class Main {
    public static void main(String[] args) {
        ClubDao clubes = new ClubDao();
        try {
            System.out.println("Clubes: " + clubes.listar());
        } catch (java.sql.SQLException e) {
            System.err.println("Error SQL [" + e.getSQLState() + "]: " + e.getMessage());
        }
    }
}