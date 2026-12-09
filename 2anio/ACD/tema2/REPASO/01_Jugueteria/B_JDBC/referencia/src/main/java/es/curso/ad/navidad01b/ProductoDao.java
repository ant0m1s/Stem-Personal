package es.curso.ad.navidad01b;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

public class ProductoDao {
    private Connection abrir() throws SQLException {
        return Conexion.abrir();
    }

    // ===== 1. CRUD de productos =====

    // Plantilla C: INSERT con ID generado. La FK de categoria_id la controla MySQL (1452).
    public int crearProducto(String nombre, BigDecimal precio, int stock, int categoriaId) throws SQLException {
        validarNombre(nombre);
        validarPrecio(precio);
        if (stock < 0) {
            throw new IllegalArgumentException("El stock no puede ser negativo");
        }
        String sql = "INSERT INTO producto(nombre, precio, stock, categoria_id) VALUES (?, ?, ?, ?)";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, nombre.trim());
            st.setBigDecimal(2, precio);
            st.setInt(3, stock);
            st.setInt(4, categoriaId);
            st.executeUpdate();
            try (ResultSet claves = st.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getInt(1);
                }
                throw new SQLException("No se ha generado el ID del producto");
            }
        }
    }

    // Plantilla A: lista ordenada por ID
    public List<Producto> listarProductos() throws SQLException {
        List<Producto> resultado = new ArrayList<>();
        String sql = "SELECT id, nombre, precio, stock FROM producto ORDER BY id";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql);
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                resultado.add(leerProducto(rs));
            }
        }
        return resultado;
    }

    // Plantilla B: una fila por clave
    public Optional<Producto> buscarProducto(int id) throws SQLException {
        String sql = "SELECT id, nombre, precio, stock FROM producto WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(leerProducto(rs));
                }
            }
        }
        return Optional.empty();
    }

    // Plantilla D: UPDATE con filas afectadas
    public boolean cambiarPrecio(int id, BigDecimal precio) throws SQLException {
        validarPrecio(precio);
        String sql = "UPDATE producto SET precio = ? WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setBigDecimal(1, precio);
            st.setInt(2, id);
            return st.executeUpdate() == 1;
        }
    }

    // Plantilla D: DELETE. Si tiene pedidos, la FK lanza SQLException 1451 (no se borran los pedidos).
    public boolean borrarProducto(int id) throws SQLException {
        String sql = "DELETE FROM producto WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            return st.executeUpdate() == 1;
        }
    }

    // ===== 2. Registrar un pedido (plantilla F2) =====
    public int registrarPedido(int clienteId, int productoId, int cantidad) throws SQLException {
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser positiva");
        }
        try (Connection con = abrir()) {
            con.setAutoCommit(false);
            try {
                // 1. Leer el precio unitario (y bloquear la fila del producto)
                BigDecimal precio;
                try (PreparedStatement st = con.prepareStatement(
                        "SELECT precio FROM producto WHERE id = ? FOR UPDATE")) {
                    st.setInt(1, productoId);
                    try (ResultSet rs = st.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("El producto " + productoId + " no existe");
                        }
                        precio = rs.getBigDecimal("precio");
                    }
                }
                BigDecimal importe = precio.multiply(BigDecimal.valueOf(cantidad));

                // 2. Descontar stock solo si quedan suficientes
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE producto SET stock = stock - ? WHERE id = ? AND stock >= ?")) {
                    st.setInt(1, cantidad);
                    st.setInt(2, productoId);
                    st.setInt(3, cantidad);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("Stock insuficiente del producto " + productoId);
                    }
                }

                // 3. Insertar el pedido (si el cliente no existe, la FK lanza 1452)
                int idPedido;
                try (PreparedStatement st = con.prepareStatement(
                        "INSERT INTO pedido(cliente_id, producto_id, cantidad, importe) VALUES (?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    st.setInt(1, clienteId);
                    st.setInt(2, productoId);
                    st.setInt(3, cantidad);
                    st.setBigDecimal(4, importe);
                    st.executeUpdate();
                    try (ResultSet claves = st.getGeneratedKeys()) {
                        if (!claves.next()) {
                            throw new SQLException("No se ha generado el ID del pedido");
                        }
                        idPedido = claves.getInt(1);
                    }
                }

                con.commit();          // solo al terminar las dos escrituras
                return idPedido;
            } catch (SQLException e) {
                con.rollback();        // deshace también el descuento de stock
                throw e;
            }
        }
    }

    // Plantilla B: para comprobar el importe del pedido
    public Optional<Pedido> buscarPedido(int id) throws SQLException {
        String sql = "SELECT id, cliente_id, producto_id, cantidad, importe FROM pedido WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new Pedido(
                            rs.getInt("id"),
                            rs.getInt("cliente_id"),
                            rs.getInt("producto_id"),
                            rs.getInt("cantidad"),
                            rs.getBigDecimal("importe")));
                }
            }
        }
        return Optional.empty();
    }

    // ===== 3. Procedimiento almacenado (plantilla G) =====
    public int contarPedidosCliente(int clienteId) throws SQLException {
        try (Connection con = abrir();
             CallableStatement cs = con.prepareCall("{CALL contar_pedidos_cliente(?, ?)}")) {
            cs.setInt(1, clienteId);
            cs.registerOutParameter(2, Types.INTEGER);
            cs.execute();
            return cs.getInt(2);
        }
    }

    // ===== Auxiliares privados =====
    private Producto leerProducto(ResultSet rs) throws SQLException {
        return new Producto(
                rs.getInt("id"),
                rs.getString("nombre"),
                rs.getBigDecimal("precio"),
                rs.getInt("stock"));
    }

    private void validarNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }
    }

    private void validarPrecio(BigDecimal precio) {
        if (precio == null || precio.signum() <= 0 || precio.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("El precio debe ser positivo y con máximo dos decimales");
        }
    }
}
