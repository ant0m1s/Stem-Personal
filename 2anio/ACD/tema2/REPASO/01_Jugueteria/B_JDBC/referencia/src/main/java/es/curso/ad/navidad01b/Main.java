package es.curso.ad.navidad01b;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

public class Main {
    public static void main(String[] args) throws SQLException {
        ProductoDao dao = new ProductoDao();

        // ===== 1. CRUD con un producto temporal de categoría 1 =====
        System.out.println("=== CRUD de productos ===");
        String nombre = "Producto temporal " + System.nanoTime();
        int id = dao.crearProducto(nombre, new BigDecimal("9.99"), 4, 1);
        System.out.println("Creado con ID " + id + ": " + dao.buscarProducto(id).orElse(null));
        System.out.println("Cambiar precio a 12.50: " + dao.cambiarPrecio(id, new BigDecimal("12.50")));
        System.out.println("Tras el cambio: " + dao.buscarProducto(id).orElse(null));
        System.out.println("Borrar: " + dao.borrarProducto(id));
        System.out.println("Buscar después de borrar: " + dao.buscarProducto(id));
        System.out.println("Cambiar precio de un ID inexistente: " + dao.cambiarPrecio(99999, BigDecimal.TEN));
        System.out.println("Borrar un ID inexistente: " + dao.borrarProducto(99999));
        try {
            dao.crearProducto("Precio malo", new BigDecimal("-3"), 1, 1);
            System.out.println("ERROR: se ha aceptado un precio negativo");
        } catch (IllegalArgumentException e) {
            System.out.println("Precio negativo rechazado -> " + e.getMessage());
        }
        System.out.println("Total de productos: " + dao.listarProductos().size());

        // ===== 2. Pedido correcto: 2 unidades del producto 1 para el cliente 1 =====
        System.out.println("\n=== Pedido correcto ===");
        int stockAntes = dao.buscarProducto(1).orElseThrow().stock();
        int idPedido = dao.registrarPedido(1, 1, 2);
        Pedido pedido = dao.buscarPedido(idPedido).orElseThrow();
        int stockDespues = dao.buscarProducto(1).orElseThrow().stock();
        System.out.println("Pedido " + idPedido + ": " + pedido);
        System.out.println("Importe: " + pedido.importe() + " (esperado 50.00 con los datos iniciales)");
        System.out.println("Stock del producto 1: " + stockAntes + " -> " + stockDespues);

        // ===== Pedido con cliente -1: el UPDATE se hace, el INSERT falla por la FK -> rollback =====
        System.out.println("\n=== Pedido con cliente inexistente (rollback) ===");
        int stockPrevio = dao.buscarProducto(1).orElseThrow().stock();
        try {
            dao.registrarPedido(-1, 1, 1);
            System.out.println("ERROR: se ha registrado un pedido con cliente inexistente");
        } catch (SQLException e) {
            System.out.println("Rechazado -> código " + e.getErrorCode() + ": " + e.getMessage());
        }
        int stockTras = dao.buscarProducto(1).orElseThrow().stock();
        System.out.println("Stock del producto 1: " + stockPrevio + " -> " + stockTras
                + (stockPrevio == stockTras ? " (sin cambios: rollback correcto)" : " (ERROR)"));

        // ===== Stock insuficiente y producto inexistente =====
        System.out.println("\n=== Otros fallos del pedido ===");
        try {
            dao.registrarPedido(1, 1, 1000);
            System.out.println("ERROR: se ha aceptado un pedido sin stock");
        } catch (SQLException e) {
            System.out.println("Stock insuficiente -> " + e.getMessage());
        }
        try {
            dao.registrarPedido(1, 99999, 1);
            System.out.println("ERROR: se ha aceptado un producto inexistente");
        } catch (SQLException e) {
            System.out.println("Producto inexistente -> " + e.getMessage());
        }

        // ===== Producto con pedidos: la FK impide borrarlo =====
        try {
            dao.borrarProducto(1);
            System.out.println("ERROR: se ha borrado un producto con pedidos");
        } catch (SQLException e) {
            System.out.println("Borrar producto con pedidos -> código " + e.getErrorCode() + " (FK)");
        }

        // ===== 3. Procedimiento almacenado =====
        System.out.println("\n=== Procedimiento contar_pedidos_cliente ===");
        System.out.println("Pedidos del cliente 1: " + dao.contarPedidosCliente(1));
        System.out.println("Pedidos del cliente 99999: " + dao.contarPedidosCliente(99999));
    }
}
