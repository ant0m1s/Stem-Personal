package es.curso.ad.navidad02b;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

public class Main {
    public static void main(String[] args) throws SQLException {
        TallerDao dao = new TallerDao();

        // ===== 1. CRUD con un taller temporal =====
        System.out.println("=== CRUD de talleres ===");
        int id = dao.crearTaller("Taller temporal " + System.nanoTime(), 10);
        System.out.println("Creado con ID " + id + ": " + dao.buscarTaller(id).orElse(null));
        System.out.println("Renombrar: " + dao.cambiarNombre(id, "Taller renombrado " + System.nanoTime()));
        System.out.println("Tras renombrar: " + dao.buscarTaller(id).orElse(null));
        System.out.println("Borrar: " + dao.borrarTaller(id));
        System.out.println("Buscar después de borrar: " + dao.buscarTaller(id));
        System.out.println("Renombrar un ID inexistente: " + dao.cambiarNombre(99999, "Nada"));
        System.out.println("Borrar un ID inexistente: " + dao.borrarTaller(99999));
        try {
            dao.borrarTaller(1);
            System.out.println("ERROR: se ha borrado un taller con reservas");
        } catch (SQLException e) {
            System.out.println("Borrar taller con reservas -> código " + e.getErrorCode() + " (FK)");
        }
        System.out.println("Total de talleres: " + dao.listarTalleres().size());

        // ===== 2. Traslado correcto: reserva 3 al taller 2 =====
        System.out.println("\n=== Trasladar la reserva 3 al taller 2 ===");
        System.out.println("Reservas del taller 2 antes (procedimiento): " + dao.contarReservasTaller(2));
        mostrarPlazas(dao, "Antes");
        System.out.println("Reserva 3 antes: " + dao.buscarReserva(3).orElse(null));
        System.out.println("Trasladar: " + dao.trasladarReserva(3, 2));
        System.out.println("Reserva 3 después: " + dao.buscarReserva(3).orElse(null));
        mostrarPlazas(dao, "Después");
        System.out.println("Reservas del taller 2 después (procedimiento): " + dao.contarReservasTaller(2));

        // ===== Traslado que viola el UNIQUE: reserva 1 (Lucía) al taller 2 -> rollback =====
        System.out.println("\n=== Trasladar la reserva 1 al taller 2 (Lucía ya está allí) ===");
        int plazas1 = dao.buscarTaller(1).orElseThrow().plazasLibres();
        int plazas2 = dao.buscarTaller(2).orElseThrow().plazasLibres();
        try {
            dao.trasladarReserva(1, 2);
            System.out.println("ERROR: se ha permitido una reserva duplicada");
        } catch (SQLException e) {
            System.out.println("Rechazado -> código " + e.getErrorCode() + ": " + e.getMessage());
        }
        boolean igual = plazas1 == dao.buscarTaller(1).orElseThrow().plazasLibres()
                && plazas2 == dao.buscarTaller(2).orElseThrow().plazasLibres();
        System.out.println("Plazas sin cambios: " + igual);
        System.out.println("Reserva 1 sin cambios: " + dao.buscarReserva(1).orElse(null));

        // ===== Otros casos =====
        System.out.println("\n=== Otros casos ===");
        try {
            dao.trasladarReserva(1, 3);
            System.out.println("ERROR: se ha ocupado una plaza en un taller lleno");
        } catch (SQLException e) {
            System.out.println("Taller 3 sin plazas -> " + e.getMessage());
        }
        System.out.println("Reserva inexistente: " + dao.trasladarReserva(99999, 2));
        System.out.println("Mismo taller de origen y destino: " + dao.trasladarReserva(1, 1));
        System.out.println("Reservas del taller 99999 (procedimiento): " + dao.contarReservasTaller(99999));
    }

    private static void mostrarPlazas(TallerDao dao, String momento) throws SQLException {
        System.out.println(momento + " -> plazas libres taller 1: "
                + dao.buscarTaller(1).orElseThrow().plazasLibres()
                + ", taller 2: " + dao.buscarTaller(2).orElseThrow().plazasLibres());
    }
}
