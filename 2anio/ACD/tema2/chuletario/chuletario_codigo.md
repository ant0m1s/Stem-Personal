# Chuletario de código (copiar desde aquí)

Este archivo tiene el mismo código que el chuletario, en texto plano.
Ábrelo en VS Code y copia desde aquí: al pegar no salen símbolos raros.
Los títulos son los mismos que en el chuletario, así que las referencias
(Sección > Apartado) valen igual. Usa Ctrl+F para buscar un apartado.

Versión R05: el código ya usa `DriverManager.getConnection(url, usuario, clave)`
y `construir(rs)`, como tu `RepositorioMysql`.
Para un proyecto estilo R01, cambia esas dos cosas por `Conexion.abrir()` y `leerClub(rs)`.

Las líneas marcadas con `// CAMBIA` son las que tienes que adaptar en cada ejercicio.


## Plantillas de métodos DAO

### Imports que suelen hacer falta en RepositorioMysql

```java
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
```

### A · Lista de filas

En la interfaz (solo la firma):

```java
List<Club> clubesPorCiudad(String ciudad) throws SQLException;
```

En RepositorioMysql:

```java
@Override
public List<Club> clubesPorCiudad(String ciudad) throws SQLException {        // CAMBIA nombre y parámetros
    List<Club> resultado = new ArrayList<>();
    String sql = "SELECT id, nombre, ciudad, presupuesto FROM club "         // CAMBIA el SQL
               + "WHERE ciudad = ? ORDER BY nombre";
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         PreparedStatement st = con.prepareStatement(sql)) {
        st.setString(1, ciudad);                                              // CAMBIA un set por cada ?
        try (ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                resultado.add(construir(rs));                                 // CAMBIA si no es un Club
            }
        }
    }
    return resultado;
}
```

Si la lista no es de Club, dentro del while crea el record a mano. Ejemplo con Jugador:

```java
resultado.add(new Jugador(
        rs.getInt("id"),
        rs.getString("nombre"),
        rs.getInt("dorsal"),
        rs.getInt("club_id")));
```

### B · Una fila por clave

```java
@Override
public Optional<Club> buscar(int id) throws SQLException {
    String sql = "SELECT id, nombre, ciudad, presupuesto FROM club WHERE id = ?";
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         PreparedStatement st = con.prepareStatement(sql)) {
        st.setInt(1, id);
        try (ResultSet rs = st.executeQuery()) {
            if (rs.next()) {
                return Optional.of(construir(rs));
            }
        }
    }
    return Optional.empty();
}
```

### C · INSERT con ID generado

```java
@Override
public int insertarJugador(String nombre, int dorsal, int clubId) throws SQLException {   // CAMBIA
    if (nombre == null || nombre.isBlank()) {
        throw new IllegalArgumentException("El nombre es obligatorio");
    }
    String sql = "INSERT INTO jugador(nombre, dorsal, club_id) VALUES (?, ?, ?)";          // CAMBIA
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         PreparedStatement st = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
        st.setString(1, nombre.trim());                                                    // CAMBIA
        st.setInt(2, dorsal);
        st.setInt(3, clubId);
        st.executeUpdate();
        try (ResultSet claves = st.getGeneratedKeys()) {
            if (claves.next()) {
                return claves.getInt(1);
            }
            throw new SQLException("No se ha generado el ID");
        }
    }
}
```

### D · UPDATE / DELETE con filas afectadas

```java
@Override
public boolean aumentarPresupuesto(int id, BigDecimal cantidad) throws SQLException {    // CAMBIA
    String sql = "UPDATE club SET presupuesto = presupuesto + ? WHERE id = ?";             // CAMBIA
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         PreparedStatement st = con.prepareStatement(sql)) {
        st.setBigDecimal(1, cantidad);                                                     // CAMBIA
        st.setInt(2, id);
        return st.executeUpdate() == 1;
    }
}
```

Traducir un error concreto de MySQL (ejemplo: FK que impide borrar, código 1451):

```java
} catch (SQLException e) {
    if (e.getErrorCode() == 1451) {
        throw new SQLException("No se puede borrar: tiene datos asociados",
                e.getSQLState(), e.getErrorCode(), e);
    }
    throw e;
}
```

### E · Agregados con un record de resultado

```java
public record ResumenClub(int id, String nombre, long totalJugadores) { }
```

```java
@Override
public List<ResumenClub> resumenes() throws SQLException {
    String sql = "SELECT c.id, c.nombre, COUNT(j.id) AS total "
               + "FROM club c LEFT JOIN jugador j ON j.club_id = c.id "
               + "GROUP BY c.id, c.nombre ORDER BY c.nombre";
    List<ResumenClub> resultado = new ArrayList<>();
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         PreparedStatement st = con.prepareStatement(sql);
         ResultSet rs = st.executeQuery()) {
        while (rs.next()) {
            resultado.add(new ResumenClub(
                    rs.getInt("id"),
                    rs.getString("nombre"),
                    rs.getLong("total")));
        }
    }
    return resultado;
}
```

### F · Transacción: varias escrituras, todo o nada

Ejemplo: insertar un padre (club) y varios hijos (jugadores) en una sola operación.

```java
@Override
public int registrarClubConPlantilla(String nombre, String ciudad, BigDecimal presupuesto,
                                     List<AltaJugador> plantilla) throws SQLException {
    // 1. Validar TODO aquí, antes de abrir la conexión

    String sqlPadre = "INSERT INTO club(nombre, ciudad, presupuesto) VALUES (?, ?, ?)";
    String sqlHijo = "INSERT INTO jugador(nombre, dorsal, club_id) VALUES (?, ?, ?)";

    try (Connection con = DriverManager.getConnection(url, usuario, clave)) {
        con.setAutoCommit(false);
        try {
            int idPadre;
            try (PreparedStatement st = con.prepareStatement(sqlPadre, Statement.RETURN_GENERATED_KEYS)) {
                st.setString(1, nombre.trim());
                st.setString(2, ciudad.trim());
                st.setBigDecimal(3, presupuesto);
                st.executeUpdate();
                try (ResultSet claves = st.getGeneratedKeys()) {
                    if (!claves.next()) {
                        throw new SQLException("No se ha obtenido el ID del club");
                    }
                    idPadre = claves.getInt(1);
                }
            }
            try (PreparedStatement st = con.prepareStatement(sqlHijo)) {
                for (AltaJugador j : plantilla) {
                    st.setString(1, j.nombre().trim());
                    st.setInt(2, j.dorsal());
                    st.setInt(3, idPadre);
                    st.executeUpdate();
                }
            }
            con.commit();
            return idPadre;
        } catch (SQLException e) {
            con.rollback();
            throw e;
        }
    }
}
```


## Consultas SQL comunes

Cada bloque trae el SQL y debajo los `set` que necesita, en orden.

Filtrar por igualdad:

```java
String sql = "SELECT id, nombre, ciudad, presupuesto FROM club "
           + "WHERE ciudad = ? ORDER BY nombre";
st.setString(1, ciudad);
```

Un rango, extremos incluidos + ordenar por dos criterios:

```java
String sql = "SELECT id, nombre, ciudad, presupuesto FROM club "
           + "WHERE presupuesto BETWEEN ? AND ? ORDER BY presupuesto DESC, nombre";
st.setBigDecimal(1, minimo);
st.setBigDecimal(2, maximo);
```

Texto que contiene algo:

```java
String sql = "SELECT id, nombre, ciudad, presupuesto FROM club "
           + "WHERE nombre LIKE ? ORDER BY nombre";
st.setString(1, "%" + texto + "%");
```

Hijos de un padre:

```java
String sql = "SELECT id, nombre, dorsal, club_id FROM jugador "
           + "WHERE club_id = ? ORDER BY dorsal";
st.setInt(1, clubId);
```

Contar hijos, incluidos los que tienen 0:

```java
String sql = "SELECT c.id, c.nombre, COUNT(j.id) AS total "
           + "FROM club c LEFT JOIN jugador j ON j.club_id = c.id "
           + "GROUP BY c.id, c.nombre ORDER BY c.nombre";
```

La misma tabla dos veces (alias) + participa como A o como B:

```java
String sql = "SELECT m.id, o.nombre AS origen, d.nombre AS destino, m.importe "
           + "FROM movimiento m "
           + "JOIN club o ON m.club_origen_id = o.id "
           + "JOIN club d ON m.club_destino_id = d.id "
           + "WHERE m.club_origen_id = ? OR m.club_destino_id = ? "
           + "ORDER BY m.id DESC";
st.setInt(1, clubId);
st.setInt(2, clubId);
```

Leer esas columnas (por el alias):

```java
resultado.add(new MovimientoClub(
        rs.getLong("id"),
        rs.getString("origen"),
        rs.getString("destino"),
        rs.getBigDecimal("importe")));
```

Sumar sin cargar en memoria:

```java
String sql = "UPDATE club SET presupuesto = presupuesto + ? WHERE id = ?";
st.setBigDecimal(1, cantidad);
st.setInt(2, id);
```

Borrar solo si no tiene hijos:

```java
String sql = "DELETE FROM club WHERE id = ? "
           + "AND NOT EXISTS (SELECT 1 FROM jugador WHERE club_id = ?)";
st.setInt(1, id);
st.setInt(2, id);
```


## Errores y excepciones

Los dos catch del main:

```java
} catch (SQLException e) {
    System.err.println("Error SQL [" + e.getSQLState() + ", " + e.getErrorCode() + "]: " + e.getMessage());
} catch (IllegalArgumentException e) {
    System.err.println("Dato no válido: " + e.getMessage());
}
```

Comandos de MySQL (PowerShell, con Docker en marcha):

```powershell
docker exec -it $(docker ps -qf "publish=3307") mysql -uad_user -pad_pass ad_ud2 -e "SHOW TABLES;"
docker exec -it $(docker ps -qf "publish=3307") mysql -uad_user -pad_pass ad_ud2 -e "SELECT * FROM club;"
docker exec -it $(docker ps -qf "publish=3307") mysql -uad_user -pad_pass ad_ud2 -e "SHOW CREATE TABLE jugador\G"
```

Crear movimientos de prueba (entrada y salida del club 1):

```powershell
docker exec -it $(docker ps -qf "publish=3307") mysql -uad_user -pad_pass ad_ud2 -e "INSERT INTO movimiento(club_origen_id, club_destino_id, importe) VALUES (1, 2, 1.00), (2, 1, 1.00);"
```


## Patrones de prueba

### Pruebas que imprimen (try/catch por caso)

Caso de error de MySQL:

```java
try {
    repo.operacion(...);
    System.out.println("ERROR: se ha permitido algo que debía fallar");
} catch (SQLException e) {
    System.out.println("Rechazado -> SQLState=" + e.getSQLState() + ", código=" + e.getErrorCode());
}
```

Caso de validación en Java:

```java
try {
    repo.clubesPorPresupuesto(BigDecimal.TEN, BigDecimal.ZERO);
    System.out.println("ERROR: se ha aceptado un dato inválido");
} catch (IllegalArgumentException e) {
    System.out.println("Dato inválido rechazado -> " + e.getMessage());
}
```

### Pruebas que fallan de verdad (AssertionError)

```java
private static void comprobar(boolean condicion, String mensaje) {
    if (!condicion) {
        throw new AssertionError(mensaje);
    }
}
```

Que existe y recuperarlo:

```java
Club club = repo.buscar(id).orElseThrow(() -> new AssertionError("Club no encontrado"));
```

Un tamaño:

```java
comprobar(lista.size() == 3, "Debe haber 3 elementos");
```

Una lista vacía:

```java
comprobar(lista.isEmpty(), "La lista debe estar vacía");
```

Un texto:

```java
comprobar(club.nombre().equals(nombre), "Nombre incorrecto");
```

Un BigDecimal:

```java
comprobar(club.presupuesto().compareTo(presupuesto) == 0, "Presupuesto incorrecto");
```

Todos los elementos cumplen algo:

```java
for (Jugador j : plantilla) {
    comprobar(j.clubId() == id, "El jugador " + j.nombre() + " tiene un club_id incorrecto");
}
```

Un orden:

```java
comprobar(plantilla.get(0).dorsal() == 3
        && plantilla.get(1).dorsal() == 8
        && plantilla.get(2).dorsal() == 10, "Orden de dorsales incorrecto");
```

Que algo NO está:

```java
for (Club c : repo.listar()) {
    comprobar(!c.nombre().equals(nombreFallido), "El club no debería existir");
}
```

Comprobar que una operación lanza SQLException con un código concreto:

```java
boolean fallo = false;
try {
    repo.operacionQueDebeFallar(...);
} catch (SQLException e) {
    if (e.getErrorCode() != 1062) {
        throw e;
    }
    fallo = true;
}
comprobar(fallo, "Debería haber lanzado SQLException 1062");
```

Comprobar que se rechaza un dato inválido:

```java
try {
    repo.clubesPorPresupuesto(BigDecimal.TEN, BigDecimal.ZERO);
    throw new AssertionError("No se rechazó el rango inválido");
} catch (IllegalArgumentException esperada) {
    // correcto: se rechaza antes de consultar MySQL
}
```

### Nombres únicos en cada ejecución

```java
String nombre = "Club prueba " + System.nanoTime();
```

```java
String nombre = "Club prueba " + java.util.UUID.randomUUID();
```


## Java que se repite en todos los ejercicios

### BigDecimal

```java
BigDecimal a = new BigDecimal("10.50");     // siempre con comillas
BigDecimal cero = BigDecimal.ZERO;
boolean positivo = a.signum() > 0;
boolean noNegativo = a.signum() >= 0;
boolean mayor = a.compareTo(cero) > 0;
boolean iguales = a.compareTo(new BigDecimal("10.5")) == 0;
int decimales = a.stripTrailingZeros().scale();
BigDecimal suma = a.add(new BigDecimal("0.25"));
```

### Validación de un rango (mínimo y máximo)

```java
if (minimo == null || maximo == null
        || minimo.signum() < 0 || maximo.signum() < 0
        || minimo.compareTo(maximo) > 0) {
    throw new IllegalArgumentException("Rango no válido");
}
```

### Records

```java
public record Club(int id, String nombre, String ciudad, BigDecimal presupuesto) { }
```

```java
public record Jugador(int id, String nombre, int dorsal, int clubId) { }
```

```java
public record MovimientoClub(long id, String origen, String destino, BigDecimal importe) { }
```

```java
public record AltaJugador(String nombre, int dorsal) { }
```

### Optional

```java
Club c1 = repo.buscar(id).orElseThrow();
Club c2 = repo.buscar(id).orElseThrow(() -> new AssertionError("No existe"));
Club c3 = repo.buscar(id).orElse(null);
boolean existe = repo.buscar(id).isPresent();
```

### Validaciones típicas de entrada

```java
if (nombre == null || nombre.isBlank()) {
    throw new IllegalArgumentException("El nombre no puede estar vacío");
}
if (ciudad == null || ciudad.isBlank()) {
    throw new IllegalArgumentException("La ciudad no puede estar vacía");
}
if (presupuesto == null || presupuesto.signum() < 0
        || presupuesto.stripTrailingZeros().scale() > 2) {
    throw new IllegalArgumentException("Presupuesto no válido");
}
if (plantilla == null || plantilla.isEmpty()) {
    throw new IllegalArgumentException("La plantilla no puede estar vacía");
}
for (AltaJugador j : plantilla) {
    if (j == null || j.nombre() == null || j.nombre().isBlank() || j.dorsal() <= 0) {
        throw new IllegalArgumentException("Jugador no válido: " + j);
    }
}
```

### Lista de records para pasar a un método

```java
List<AltaJugador> plantilla = List.of(
        new AltaJugador("Ana", 8),
        new AltaJugador("Luis", 3),
        new AltaJugador("Eva", 10));
```

### Lambdas y streams

```java
final int idBuscado = clubTemporal;
ResumenClub r = lista.stream()
        .filter(x -> x.id() == idBuscado)
        .findFirst()
        .orElseThrow();
```


## Comandos Maven (R05)

```powershell
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
cd componente
mvn clean install
cd ..\consumidor
mvn clean compile exec:java
mvn dependency:tree
```
