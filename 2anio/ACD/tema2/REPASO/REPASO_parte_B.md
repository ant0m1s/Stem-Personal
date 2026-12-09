# REPASO · Parte B: pasos y código corregido

Código probado contra los datos iniciales de cada modelo: todas las comprobaciones dan los números del enunciado.

Las soluciones completas también están en tu carpeta, en `tema2\REPASO\<modelo>\B_JDBC\referencia` (proyecto Maven listo para ejecutar). Tu carpeta `proyecto` sigue sin tocar para que lo hagas tú.

## Pasos comunes a los tres modelos

1. **Datos iniciales.** Las comprobaciones asumen los datos recién cargados. Si ya has ejecutado pruebas que cambian datos, borra la base y vuelve a cargar el script (*Errores y excepciones › Cargar un script SQL en MySQL* del chuletario).
2. **Procedimiento.** Crea `procedimiento.sql` (al lado del `pom.xml`) y cárgalo en la base del modelo:

   ```powershell
   $c = docker ps -qf "publish=3307"
   docker cp .\procedimiento.sql "${c}:/tmp/proc.sql"
   docker exec $c sh -c "mysql -uad_user -pad_pass navidad_modelo_0X < /tmp/proc.sql"
   ```
3. **DAO.** En cada método, borra la línea `throw new UnsupportedOperationException(...)` y escribe el cuerpo con la plantilla que se indica. Usa `abrir()`; los imports ya están (`java.sql.*` incluye `CallableStatement` y `Types`).
4. **Main.** Instancia el DAO y escribe las comprobaciones del enunciado; los errores esperados van cada uno en su `try/catch`.
5. **Ejecutar** desde la carpeta del proyecto: `mvn clean compile exec:java`. La segunda ejecución cambia algunos números (el stock baja otra vez, la reserva 3 ya está en el taller 2…): para repetir con los números del enunciado, vuelve a cargar los datos iniciales.


---

## 01B · Pedidos de Navidad

Base: `navidad_modelo_01` · script: `01_jugueteria.sql` · paquete: `es.curso.ad.navidad01b`

### Pasos

1. **CRUD (plantillas C, A, B, D):** `crearProducto` valida nombre, precio (positivo y con dos decimales como máximo) y stock (no negativo), inserta y devuelve el ID. `listarProductos` ordena por ID; `buscarProducto` devuelve `Optional`; `cambiarPrecio` y `borrarProducto` devuelven `executeUpdate() == 1`. No captures el error de la FK al borrar: lo lanza MySQL (1451).
2. **`registrarPedido` (plantilla F2):** valida la cantidad, abre una sola conexión, `setAutoCommit(false)`, lee el precio con `SELECT ... FOR UPDATE` (si no hay fila, `SQLException`), calcula `precio.multiply(BigDecimal.valueOf(cantidad))`, descuenta con `UPDATE ... WHERE id = ? AND stock >= ?` comprobando que afecta a 1 fila, inserta el pedido con `RETURN_GENERATED_KEYS`, `commit` y devuelve el ID. En el `catch`, `rollback` y `throw e`.
3. **`buscarPedido` (plantilla B)** para comprobar el importe.
4. **Procedimiento (plantilla G):** crea `procedimiento.sql` con `contar_pedidos_cliente` (`COUNT(*)` de pedidos del cliente), cárgalo y llámalo con `CallableStatement` + `registerOutParameter(2, Types.INTEGER)`.
5. **`Main`:** producto temporal (crear, buscar, cambiar precio, borrar); pedido de 2 unidades del producto 1 para el cliente 1 (importe 50, stock 10 → 8); pedido con cliente -1 (la FK falla y el stock vuelve a su valor); stock insuficiente; producto inexistente; procedimiento para el cliente 1 y uno inexistente.

### Código corregido

**`procedimiento.sql`**

```sql
-- Modelo 01 · B · Procedimiento almacenado
-- Número de pedidos de un cliente (no la suma de unidades). 0 si no tiene.
DROP PROCEDURE IF EXISTS contar_pedidos_cliente;
DELIMITER //
CREATE PROCEDURE contar_pedidos_cliente(IN p_cliente_id INT, OUT p_total INT)
BEGIN
    SELECT COUNT(*) INTO p_total
    FROM pedido
    WHERE cliente_id = p_cliente_id;
END //
DELIMITER ;
```

**`ProductoDao.java`**

```java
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
```

**`Main.java`**

```java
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
```


---

## 02B · Talleres de Navidad

Base: `navidad_modelo_02` · script: `02_mercadillo.sql` · paquete: `es.curso.ad.navidad02b`

### Pasos

1. **CRUD (plantillas C, A, B, D):** `crearTaller` valida nombre y plazas (no negativas) e inserta solo `nombre` y `plazas_libres`. Listar por ID, `Optional` en la búsqueda, `boolean` en renombrar y borrar. Si el taller tiene reservas, MySQL impide borrarlo (1451).
2. **`trasladarReserva` (plantilla F2 con salida anticipada):** una sola conexión con `setAutoCommit(false)`. Lee el `taller_id` de la reserva; si no existe o el destino es el mismo, `con.rollback(); return false;`. Después, en este orden: restar una plaza al destino solo si tiene (`WHERE id = ? AND plazas_libres > 0`), sumar una plaza al origen y cambiar el `taller_id` de la reserva, comprobando en cada `UPDATE` que afecta a 1 fila. `commit` y `return true`. En el `catch`, `rollback` y `throw e` (aquí llega el 1062 del UNIQUE).
3. **`buscarReserva` (plantilla B)** para comprobar el cambio.
4. **Procedimiento (plantilla G):** `contar_reservas_taller` con `COUNT(*)` de reservas del taller.
5. **`Main`:** taller temporal (crear, buscar, renombrar, borrar); trasladar la reserva 3 al taller 2 (plazas del taller 1: 3 → 4; taller 2: 4 → 3) con el procedimiento antes y después; trasladar la reserva 1 al taller 2 (1062 y todo igual); taller 3 sin plazas; reserva inexistente.

### Código corregido

**`procedimiento.sql`**

```sql
-- Modelo 02 · B · Procedimiento almacenado
-- Número de reservas de un taller. 0 si no tiene.
DROP PROCEDURE IF EXISTS contar_reservas_taller;
DELIMITER //
CREATE PROCEDURE contar_reservas_taller(IN p_taller_id INT, OUT p_total INT)
BEGIN
    SELECT COUNT(*) INTO p_total
    FROM reserva
    WHERE taller_id = p_taller_id;
END //
DELIMITER ;
```

**`TallerDao.java`**

```java
package es.curso.ad.navidad02b;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

public class TallerDao {
    private Connection abrir() throws SQLException {
        return Conexion.abrir();
    }

    // ===== 1. CRUD de talleres =====

    // Plantilla C: INSERT con ID generado (puesto_id y el resto quedan por defecto)
    public int crearTaller(String nombre, int plazasLibres) throws SQLException {
        validarNombre(nombre);
        if (plazasLibres < 0) {
            throw new IllegalArgumentException("Las plazas no pueden ser negativas");
        }
        String sql = "INSERT INTO taller(nombre, plazas_libres) VALUES (?, ?)";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, nombre.trim());
            st.setInt(2, plazasLibres);
            st.executeUpdate();
            try (ResultSet claves = st.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getInt(1);
                }
                throw new SQLException("No se ha generado el ID del taller");
            }
        }
    }

    // Plantilla A: lista ordenada por ID
    public List<Taller> listarTalleres() throws SQLException {
        List<Taller> resultado = new ArrayList<>();
        String sql = "SELECT id, nombre, plazas_libres FROM taller ORDER BY id";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql);
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                resultado.add(leerTaller(rs));
            }
        }
        return resultado;
    }

    // Plantilla B: una fila por clave
    public Optional<Taller> buscarTaller(int id) throws SQLException {
        String sql = "SELECT id, nombre, plazas_libres FROM taller WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(leerTaller(rs));
                }
            }
        }
        return Optional.empty();
    }

    // Plantilla D: UPDATE con filas afectadas
    public boolean cambiarNombre(int id, String nombre) throws SQLException {
        validarNombre(nombre);
        String sql = "UPDATE taller SET nombre = ? WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setString(1, nombre.trim());
            st.setInt(2, id);
            return st.executeUpdate() == 1;
        }
    }

    // Plantilla D: DELETE. Si tiene reservas, la FK lanza SQLException 1451.
    public boolean borrarTaller(int id) throws SQLException {
        String sql = "DELETE FROM taller WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            return st.executeUpdate() == 1;
        }
    }

    // ===== 2. Cambiar una reserva de taller (plantilla F2) =====
    public boolean trasladarReserva(int reservaId, int tallerDestinoId) throws SQLException {
        try (Connection con = abrir()) {
            con.setAutoCommit(false);
            try {
                // 1. Leer el taller de origen de la reserva
                int origenId;
                try (PreparedStatement st = con.prepareStatement(
                        "SELECT taller_id FROM reserva WHERE id = ? FOR UPDATE")) {
                    st.setInt(1, reservaId);
                    try (ResultSet rs = st.executeQuery()) {
                        if (!rs.next()) {
                            con.rollback();        // no existe la reserva: false sin modificar nada
                            return false;
                        }
                        origenId = rs.getInt("taller_id");
                    }
                }
                if (origenId == tallerDestinoId) {
                    con.rollback();                // mismo taller: false sin modificar nada
                    return false;
                }

                // 2. Ocupar una plaza en el destino, solo si le quedan
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE taller SET plazas_libres = plazas_libres - 1 WHERE id = ? AND plazas_libres > 0")) {
                    st.setInt(1, tallerDestinoId);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("El taller " + tallerDestinoId + " no existe o no tiene plazas libres");
                    }
                }

                // 3. Liberar la plaza en el origen
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE taller SET plazas_libres = plazas_libres + 1 WHERE id = ?")) {
                    st.setInt(1, origenId);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("No se ha podido liberar la plaza del taller " + origenId);
                    }
                }

                // 4. Cambiar el taller de la reserva (el UNIQUE puede lanzar 1062)
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE reserva SET taller_id = ? WHERE id = ?")) {
                    st.setInt(1, tallerDestinoId);
                    st.setInt(2, reservaId);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("No se ha podido modificar la reserva " + reservaId);
                    }
                }

                con.commit();
                return true;
            } catch (SQLException e) {
                con.rollback();                    // deshace las plazas ya modificadas
                throw e;
            }
        }
    }

    // Plantilla B: para comprobar el cambio de taller
    public Optional<Reserva> buscarReserva(int id) throws SQLException {
        String sql = "SELECT id, taller_id, participante_id FROM reserva WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new Reserva(
                            rs.getInt("id"),
                            rs.getInt("taller_id"),
                            rs.getInt("participante_id")));
                }
            }
        }
        return Optional.empty();
    }

    // ===== 3. Procedimiento almacenado (plantilla G) =====
    public int contarReservasTaller(int tallerId) throws SQLException {
        try (Connection con = abrir();
             CallableStatement cs = con.prepareCall("{CALL contar_reservas_taller(?, ?)}")) {
            cs.setInt(1, tallerId);
            cs.registerOutParameter(2, Types.INTEGER);
            cs.execute();
            return cs.getInt(2);
        }
    }

    // ===== Auxiliares privados =====
    private Taller leerTaller(ResultSet rs) throws SQLException {
        return new Taller(
                rs.getInt("id"),
                rs.getString("nombre"),
                rs.getInt("plazas_libres"));
    }

    private void validarNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }
    }
}
```

**`Main.java`**

```java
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
```


---

## 03B · Los almacenes de Reyes

Base: `navidad_modelo_03` · script: `03_cabalgata.sql` · paquete: `es.curso.ad.navidad03b`

### Pasos

1. **CRUD (plantillas C, A, B, D):** `crearRegalo` y `cambiarPeso` validan nombre y peso (positivo y con dos decimales como máximo). Listar por ID, `Optional`, `boolean`. Un regalo con existencias no se puede borrar (1451).
2. **`trasladarRegalos` (plantilla F2 con tres escrituras):** rechaza unidades no positivas y origen igual a destino con `IllegalArgumentException`. En una transacción: descontar en el origen con `WHERE regalo_id = ? AND almacen_id = ? AND unidades >= ?`, sumar en el destino (la fila debe existir: si afecta a 0 filas, `SQLException`) e insertar el traslado devolviendo su ID. `commit`; en el `catch`, `rollback` y `throw e`.
3. **`consultarExistencia` y `contarTraslados` (plantilla H):** `Optional<Integer>` con `rs.next() ? Optional.of(...) : Optional.empty()`, y `SELECT COUNT(*)`.
4. **Procedimiento (plantilla G):** `total_unidades_almacen` con `COALESCE(SUM(unidades), 0)`.
5. **`Main`:** regalo temporal (crear, buscar, cambiar peso, borrar); trasladar 3 unidades del regalo 1 del almacén 1 al 2 (8 → 5, 2 → 5, traslados 12 → 13); trasladar 1 unidad al almacén 3 (falla y nada cambia); sin unidades suficientes; origen igual a destino; totales de los almacenes 1, 2 y 3 (127, 122 y 0).

### Código corregido

**`procedimiento.sql`**

```sql
-- Modelo 03 · B · Procedimiento almacenado
-- Suma de unidades de todos los regalos de un almacén. 0 si no tiene existencias.
DROP PROCEDURE IF EXISTS total_unidades_almacen;
DELIMITER //
CREATE PROCEDURE total_unidades_almacen(IN p_almacen_id INT, OUT p_total INT)
BEGIN
    SELECT COALESCE(SUM(unidades), 0) INTO p_total
    FROM existencia
    WHERE almacen_id = p_almacen_id;
END //
DELIMITER ;
```

**`RegaloDao.java`**

```java
package es.curso.ad.navidad03b;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

public class RegaloDao {
    private Connection abrir() throws SQLException {
        return Conexion.abrir();
    }

    // ===== 1. CRUD de regalos =====

    // Plantilla C: INSERT con ID generado
    public int crearRegalo(String nombre, BigDecimal peso) throws SQLException {
        validarNombre(nombre);
        validarPeso(peso);
        String sql = "INSERT INTO regalo(nombre, peso) VALUES (?, ?)";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            st.setString(1, nombre.trim());
            st.setBigDecimal(2, peso);
            st.executeUpdate();
            try (ResultSet claves = st.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getInt(1);
                }
                throw new SQLException("No se ha generado el ID del regalo");
            }
        }
    }

    // Plantilla A: lista ordenada por ID
    public List<Regalo> listarRegalos() throws SQLException {
        List<Regalo> resultado = new ArrayList<>();
        String sql = "SELECT id, nombre, peso FROM regalo ORDER BY id";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql);
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                resultado.add(leerRegalo(rs));
            }
        }
        return resultado;
    }

    // Plantilla B: una fila por clave
    public Optional<Regalo> buscarRegalo(int id) throws SQLException {
        String sql = "SELECT id, nombre, peso FROM regalo WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            try (ResultSet rs = st.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(leerRegalo(rs));
                }
            }
        }
        return Optional.empty();
    }

    // Plantilla D: UPDATE con filas afectadas
    public boolean cambiarPeso(int id, BigDecimal peso) throws SQLException {
        validarPeso(peso);
        String sql = "UPDATE regalo SET peso = ? WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setBigDecimal(1, peso);
            st.setInt(2, id);
            return st.executeUpdate() == 1;
        }
    }

    // Plantilla D: DELETE. Si tiene existencias o traslados, la FK lanza SQLException 1451.
    public boolean borrarRegalo(int id) throws SQLException {
        String sql = "DELETE FROM regalo WHERE id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, id);
            return st.executeUpdate() == 1;
        }
    }

    // ===== 2. Traslado de regalos (plantilla F2 con tres escrituras) =====
    public int trasladarRegalos(int regaloId, int origenId, int destinoId, int unidades) throws SQLException {
        if (unidades <= 0) {
            throw new IllegalArgumentException("Las unidades deben ser positivas");
        }
        if (origenId == destinoId) {
            throw new IllegalArgumentException("El almacén de origen y el de destino no pueden ser iguales");
        }
        try (Connection con = abrir()) {
            con.setAutoCommit(false);
            try {
                // 1. Descontar en el origen solo si hay unidades suficientes
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE existencia SET unidades = unidades - ? "
                        + "WHERE regalo_id = ? AND almacen_id = ? AND unidades >= ?")) {
                    st.setInt(1, unidades);
                    st.setInt(2, regaloId);
                    st.setInt(3, origenId);
                    st.setInt(4, unidades);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("El almacén " + origenId + " no tiene " + unidades
                                + " unidades del regalo " + regaloId);
                    }
                }

                // 2. Sumar en el destino: la fila debe existir (no se crea)
                try (PreparedStatement st = con.prepareStatement(
                        "UPDATE existencia SET unidades = unidades + ? WHERE regalo_id = ? AND almacen_id = ?")) {
                    st.setInt(1, unidades);
                    st.setInt(2, regaloId);
                    st.setInt(3, destinoId);
                    if (st.executeUpdate() != 1) {
                        throw new SQLException("El almacén " + destinoId + " no tiene fila de existencia del regalo "
                                + regaloId);
                    }
                }

                // 3. Registrar el traslado y devolver su ID
                int idTraslado;
                try (PreparedStatement st = con.prepareStatement(
                        "INSERT INTO traslado(regalo_id, origen_id, destino_id, unidades) VALUES (?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    st.setInt(1, regaloId);
                    st.setInt(2, origenId);
                    st.setInt(3, destinoId);
                    st.setInt(4, unidades);
                    st.executeUpdate();
                    try (ResultSet claves = st.getGeneratedKeys()) {
                        if (!claves.next()) {
                            throw new SQLException("No se ha generado el ID del traslado");
                        }
                        idTraslado = claves.getInt(1);
                    }
                }

                con.commit();          // solo al terminar las tres escrituras
                return idTraslado;
            } catch (SQLException e) {
                con.rollback();        // deshace el descuento del origen
                throw e;
            }
        }
    }

    // Plantilla H: un valor que puede no existir
    public Optional<Integer> consultarExistencia(int regaloId, int almacenId) throws SQLException {
        String sql = "SELECT unidades FROM existencia WHERE regalo_id = ? AND almacen_id = ?";
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, regaloId);
            st.setInt(2, almacenId);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? Optional.of(rs.getInt(1)) : Optional.empty();
            }
        }
    }

    // Plantilla H: un número
    public int contarTraslados() throws SQLException {
        try (Connection con = abrir();
             PreparedStatement st = con.prepareStatement("SELECT COUNT(*) FROM traslado");
             ResultSet rs = st.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ===== 3. Procedimiento almacenado (plantilla G) =====
    public int totalUnidadesAlmacen(int almacenId) throws SQLException {
        try (Connection con = abrir();
             CallableStatement cs = con.prepareCall("{CALL total_unidades_almacen(?, ?)}")) {
            cs.setInt(1, almacenId);
            cs.registerOutParameter(2, Types.INTEGER);
            cs.execute();
            return cs.getInt(2);
        }
    }

    // ===== Auxiliares privados =====
    private Regalo leerRegalo(ResultSet rs) throws SQLException {
        return new Regalo(
                rs.getInt("id"),
                rs.getString("nombre"),
                rs.getBigDecimal("peso"));
    }

    private void validarNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }
    }

    private void validarPeso(BigDecimal peso) {
        if (peso == null || peso.signum() <= 0 || peso.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("El peso debe ser positivo y con máximo dos decimales");
        }
    }
}
```

**`Main.java`**

```java
package es.curso.ad.navidad03b;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;

public class Main {
    public static void main(String[] args) throws SQLException {
        RegaloDao dao = new RegaloDao();

        // ===== 1. CRUD con un regalo temporal =====
        System.out.println("=== CRUD de regalos ===");
        int id = dao.crearRegalo("Regalo temporal " + System.nanoTime(), new BigDecimal("1.25"));
        System.out.println("Creado con ID " + id + ": " + dao.buscarRegalo(id).orElse(null));
        System.out.println("Cambiar peso a 2.50: " + dao.cambiarPeso(id, new BigDecimal("2.50")));
        System.out.println("Tras el cambio: " + dao.buscarRegalo(id).orElse(null));
        System.out.println("Borrar: " + dao.borrarRegalo(id));
        System.out.println("Buscar después de borrar: " + dao.buscarRegalo(id));
        System.out.println("Cambiar peso de un ID inexistente: " + dao.cambiarPeso(99999, BigDecimal.ONE));
        System.out.println("Borrar un ID inexistente: " + dao.borrarRegalo(99999));
        try {
            dao.borrarRegalo(1);
            System.out.println("ERROR: se ha borrado un regalo con existencias");
        } catch (SQLException e) {
            System.out.println("Borrar regalo con existencias -> código " + e.getErrorCode() + " (FK)");
        }
        System.out.println("Total de regalos: " + dao.listarRegalos().size());

        // ===== 2. Traslado correcto: 3 unidades del regalo 1, del almacén 1 al 2 =====
        System.out.println("\n=== Trasladar 3 unidades del regalo 1 del almacén 1 al 2 ===");
        mostrarEstado(dao, "Antes");
        int idTraslado = dao.trasladarRegalos(1, 1, 2, 3);
        System.out.println("Traslado registrado con ID " + idTraslado);
        mostrarEstado(dao, "Después");

        // ===== Traslado al almacén 3 (sin fila de existencia) -> rollback =====
        System.out.println("\n=== Trasladar 1 unidad del regalo 1 del almacén 1 al 3 (sin fila) ===");
        Optional<Integer> origenAntes = dao.consultarExistencia(1, 1);
        int trasladosAntes = dao.contarTraslados();
        try {
            dao.trasladarRegalos(1, 1, 3, 1);
            System.out.println("ERROR: se ha trasladado a un almacén sin fila de existencia");
        } catch (SQLException e) {
            System.out.println("Rechazado -> " + e.getMessage());
        }
        System.out.println("Unidades en el almacén 1: " + origenAntes.orElse(null) + " -> "
                + dao.consultarExistencia(1, 1).orElse(null) + " (el descuento se ha revertido)");
        System.out.println("Traslados: " + trasladosAntes + " -> " + dao.contarTraslados()
                + " (no se ha añadido ninguno)");
        System.out.println("Existencia del regalo 1 en el almacén 3: " + dao.consultarExistencia(1, 3));

        // ===== Otros casos =====
        System.out.println("\n=== Otros casos ===");
        try {
            dao.trasladarRegalos(1, 1, 2, 1000);
            System.out.println("ERROR: se ha trasladado sin unidades suficientes");
        } catch (SQLException e) {
            System.out.println("Sin unidades suficientes -> " + e.getMessage());
        }
        try {
            dao.trasladarRegalos(1, 1, 1, 1);
            System.out.println("ERROR: se ha aceptado origen igual a destino");
        } catch (IllegalArgumentException e) {
            System.out.println("Origen igual a destino -> " + e.getMessage());
        }

        // ===== 3. Procedimiento almacenado =====
        System.out.println("\n=== Procedimiento total_unidades_almacen ===");
        System.out.println("Almacén 1: " + dao.totalUnidadesAlmacen(1) + " (esperado 127 tras el traslado)");
        System.out.println("Almacén 2: " + dao.totalUnidadesAlmacen(2) + " (esperado 122 tras el traslado)");
        System.out.println("Almacén 3: " + dao.totalUnidadesAlmacen(3) + " (esperado 0)");
    }

    private static void mostrarEstado(RegaloDao dao, String momento) throws SQLException {
        System.out.println(momento + " -> almacén 1: " + dao.consultarExistencia(1, 1).orElse(null)
                + ", almacén 2: " + dao.consultarExistencia(1, 2).orElse(null)
                + ", traslados: " + dao.contarTraslados());
    }
}
```
