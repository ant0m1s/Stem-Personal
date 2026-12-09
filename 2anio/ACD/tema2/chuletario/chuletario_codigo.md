# Chuletario de código (copiar desde aquí)

Este archivo tiene el mismo código que el chuletario, en texto plano.
Ábrelo en VS Code y copia desde aquí: al pegar no salen símbolos raros.
Los títulos son los mismos que en el chuletario, así que las referencias
(Sección > Apartado) valen igual. Usa Ctrl+F para buscar un apartado.

Versión R05: el código ya usa `DriverManager.getConnection(url, usuario, clave)`
y `construir(rs)`, como tu `RepositorioMysql`.
Para un proyecto estilo R01, cambia esas dos cosas por `Conexion.abrir()` y `leerClub(rs)`.

Para REPASO: los proyectos traen un método privado `abrir()`, así que cambia
`DriverManager.getConnection(url, usuario, clave)` por `abrir()`. No hay `construir`:
crea cada record con `new ...` dentro del while.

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

### F2 · Transacción con lectura y UPDATE condicionado

Leer un dato, descontar solo si hay suficiente, sumar en el otro lado y registrar.

```java
public int transferir(int origenId, int destinoId, BigDecimal importe) throws SQLException {
    if (origenId == destinoId) {
        throw new IllegalArgumentException("Origen y destino iguales");
    }
    if (importe == null || importe.signum() <= 0) {
        throw new IllegalArgumentException("Importe no válido");
    }

    try (Connection con = DriverManager.getConnection(url, usuario, clave)) {
        con.setAutoCommit(false);
        try {
            // 1. LEER un dato dentro de la transacción (FOR UPDATE bloquea la fila hasta el commit)
            BigDecimal saldo;
            try (PreparedStatement st = con.prepareStatement(
                    "SELECT presupuesto FROM club WHERE id = ? FOR UPDATE")) {
                st.setInt(1, origenId);
                try (ResultSet rs = st.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("El club de origen no existe");
                    }
                    saldo = rs.getBigDecimal("presupuesto");
                }
            }

            // 2. DESCONTAR solo si hay suficiente: la condición va en el WHERE
            try (PreparedStatement st = con.prepareStatement(
                    "UPDATE club SET presupuesto = presupuesto - ? WHERE id = ? AND presupuesto >= ?")) {
                st.setBigDecimal(1, importe);
                st.setInt(2, origenId);
                st.setBigDecimal(3, importe);
                if (st.executeUpdate() != 1) {
                    throw new SQLException("Saldo insuficiente");
                }
            }

            // 3. SUMAR en el otro lado
            try (PreparedStatement st = con.prepareStatement(
                    "UPDATE club SET presupuesto = presupuesto + ? WHERE id = ?")) {
                st.setBigDecimal(1, importe);
                st.setInt(2, destinoId);
                if (st.executeUpdate() != 1) {
                    throw new SQLException("El club de destino no existe");
                }
            }

            // 4. REGISTRAR y recuperar el ID generado
            int idMovimiento;
            try (PreparedStatement st = con.prepareStatement(
                    "INSERT INTO movimiento(club_origen_id, club_destino_id, importe) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                st.setInt(1, origenId);
                st.setInt(2, destinoId);
                st.setBigDecimal(3, importe);
                st.executeUpdate();
                try (ResultSet claves = st.getGeneratedKeys()) {
                    if (!claves.next()) {
                        throw new SQLException("No se ha generado el ID");
                    }
                    idMovimiento = claves.getInt(1);
                }
            }

            con.commit();
            return idMovimiento;
        } catch (SQLException e) {
            con.rollback();
            throw e;
        }
    }
}
```

Calcular con un dato leído (precio por cantidad):

```java
BigDecimal importe = precio.multiply(BigDecimal.valueOf(cantidad));
```

Salir con false a mitad de transacción (cuando el enunciado pide false en vez de excepción):

```java
if (origenId == destinoId) {
    con.rollback();
    return false;
}
```

### G · Procedimiento almacenado con parámetro OUT

Archivo procedimiento.sql (contar):

```sql
DROP PROCEDURE IF EXISTS contar_jugadores_club;
DELIMITER //
CREATE PROCEDURE contar_jugadores_club(IN p_club_id INT, OUT p_total INT)
BEGIN
    SELECT COUNT(*) INTO p_total
    FROM jugador
    WHERE club_id = p_club_id;
END //
DELIMITER ;
```

Variante suma (0 si no hay filas):

```sql
SELECT COALESCE(SUM(unidades), 0) INTO p_total
FROM existencia
WHERE almacen_id = p_almacen_id;
```

Probarlo en MySQL:

```sql
CALL contar_jugadores_club(1, @t);
SELECT @t;
```

Llamarlo desde Java (imports: java.sql.CallableStatement y java.sql.Types; con java.sql.* ya están):

```java
public int contarJugadoresClub(int clubId) throws SQLException {
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         CallableStatement cs = con.prepareCall("{CALL contar_jugadores_club(?, ?)}")) {
        cs.setInt(1, clubId);
        cs.registerOutParameter(2, Types.INTEGER);
        cs.execute();
        return cs.getInt(2);
    }
}
```

### H · Consulta que devuelve un solo valor

Un número (COUNT siempre devuelve una fila):

```java
public int contarMovimientos() throws SQLException {
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         PreparedStatement st = con.prepareStatement("SELECT COUNT(*) FROM movimiento");
         ResultSet rs = st.executeQuery()) {
        rs.next();
        return rs.getInt(1);
    }
}
```

Una suma (COALESCE convierte el NULL de "no hay filas" en 0):

```java
public BigDecimal presupuestoTotalPorCiudad(String ciudad) throws SQLException {
    String sql = "SELECT COALESCE(SUM(presupuesto), 0) FROM club WHERE ciudad = ?";
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         PreparedStatement st = con.prepareStatement(sql)) {
        st.setString(1, ciudad);
        try (ResultSet rs = st.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }
}
```

Un valor que puede no existir (Optional):

```java
public Optional<Integer> unidadesDe(int regaloId, int almacenId) throws SQLException {
    String sql = "SELECT unidades FROM existencia WHERE regalo_id = ? AND almacen_id = ?";
    try (Connection con = DriverManager.getConnection(url, usuario, clave);
         PreparedStatement st = con.prepareStatement(sql)) {
        st.setInt(1, regaloId);
        st.setInt(2, almacenId);
        try (ResultSet rs = st.executeQuery()) {
            return rs.next() ? Optional.of(rs.getInt(1)) : Optional.empty();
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


### Más patrones de consulta

Los que no tienen ninguno, con LEFT JOIN:

```java
String sql = "SELECT c.id, c.nombre "
           + "FROM club c LEFT JOIN jugador j ON j.club_id = c.id "
           + "WHERE j.id IS NULL "
           + "ORDER BY c.nombre";
```

Los que no tienen ninguno, con NOT EXISTS:

```java
String sql = "SELECT c.id, c.nombre FROM club c "
           + "WHERE NOT EXISTS (SELECT 1 FROM jugador j WHERE j.club_id = c.id) "
           + "ORDER BY c.nombre";
```

UPDATE condicionado (1 = cambiado; 0 = no existe o ya estaba así):

```java
String sql = "UPDATE tabla SET disponible = FALSE WHERE id = ? AND disponible = TRUE";
st.setInt(1, id);
return st.executeUpdate() == 1;
```

JOIN entre dos tablas con filtro y orden doble:

```java
String sql = "SELECT j.id, j.nombre, j.dorsal, c.nombre AS club, c.ciudad "
           + "FROM jugador j JOIN club c ON j.club_id = c.id "
           + "WHERE c.ciudad = ? AND j.dorsal <= ? "
           + "ORDER BY c.nombre, j.nombre";
```

Validar que un texto es uno de varios valores permitidos:

```java
if (turno == null || !(turno.equals("MANANA") || turno.equals("TARDE"))) {
    throw new IllegalArgumentException("Turno no válido: " + turno);
}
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


### Cargar un script SQL en MySQL

Importante: no uses `Get-Content ... | docker exec`. PowerShell 5.1 cambia las tildes por `?`
al pasar el texto por la tubería y los datos se guardan mal (Domin??). Copia el archivo
dentro del contenedor y cárgalo allí.

Cargar el script de un modelo (con root, porque hace GRANT). Desde la carpeta del .sql:

```powershell
$c = docker ps -qf "publish=3307"
docker cp .\01_jugueteria.sql "${c}:/tmp/script.sql"
docker exec $c sh -c "mysql -uroot -proot_clase < /tmp/script.sql"
```

Comprobar que se ha creado y que las tildes se ven bien:

```powershell
docker exec -it $(docker ps -qf "publish=3307") mysql -uad_user -pad_pass navidad_modelo_01 -e "SELECT nombre FROM categoria;"
```

Cargar un procedimiento (en la base del modelo):

```powershell
$c = docker ps -qf "publish=3307"
docker cp .\procedimiento.sql "${c}:/tmp/proc.sql"
docker exec $c sh -c "mysql -uad_user -pad_pass navidad_modelo_01 < /tmp/proc.sql"
```

Volver a los datos iniciales (borrar la base y cargar otra vez; luego recargar el procedimiento):

```powershell
$c = docker ps -qf "publish=3307"
docker exec $c mysql -uroot -proot_clase -e "DROP DATABASE navidad_modelo_01;"
docker cp .\01_jugueteria.sql "${c}:/tmp/script.sql"
docker exec $c sh -c "mysql -uroot -proot_clase < /tmp/script.sql"
```

URL de Java para cada modelo:

```java
String url = "jdbc:mysql://localhost:3307/navidad_modelo_01?connectionTimeZone=UTC";
```

Dependencia del componente en el pom.xml del consumidor (copia groupId, artifactId y version del pom del componente):

```xml
<dependency>
  <groupId>es.curso.ad</groupId>
  <artifactId>componente-juguetes</artifactId>
  <version>1.0-SNAPSHOT</version>
</dependency>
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


## Comandos de Docker y MySQL

ID del contenedor de MySQL (los demás comandos usan $c):

```powershell
$c = docker ps -qf "publish=3307"
```

### Docker Compose (desde la carpeta del compose.yaml)

```powershell
docker compose up -d          # crear y arrancar (la 1.ª vez ejecuta los scripts de init)
docker compose ps             # estado de los contenedores
docker compose logs -f        # mensajes de MySQL en directo (Ctrl+C para salir)
docker compose stop           # parar sin borrar
docker compose start          # arrancar lo parado
docker compose restart        # parar y arrancar
docker compose down           # parar y borrar contenedores (los datos se conservan)
docker compose down -v        # parar y borrar contenedores Y VOLUMEN (se pierden TODOS los datos)
docker compose pull           # descargar la última versión de la imagen
```

### Docker

```powershell
docker --version
docker compose version
docker ps                     # contenedores en marcha
docker ps -a                  # todos, también los parados
docker images                 # imágenes descargadas
docker volume ls              # volúmenes (donde están los datos)
docker logs $c                # mensajes del contenedor
docker exec -it $c bash       # terminal dentro del contenedor (exit para salir)
docker cp .\archivo.sql "${c}:/tmp/archivo.sql"     # Windows -> contenedor
docker cp "${c}:/tmp/archivo.sql" .\archivo.sql     # contenedor -> Windows
docker stop $c
docker start $c
docker inspect $c             # configuración completa
docker stats                  # consumo de CPU y memoria (Ctrl+C para salir)
```

### MySQL dentro del contenedor

Consola interactiva (exit para salir):

```powershell
docker exec -it $c mysql -uad_user -pad_pass ad_ud2
docker exec -it $c mysql -uroot -proot_clase
```

Sentencias útiles dentro de la consola:

```sql
SHOW DATABASES;
USE navidad_modelo_01;
SHOW TABLES;
DESCRIBE producto;
SHOW CREATE TABLE producto\G
SHOW PROCEDURE STATUS WHERE Db = 'navidad_modelo_01';
CALL contar_pedidos_cliente(1, @t);
SELECT @t;
SHOW GRANTS FOR 'ad_user'@'%';
DROP DATABASE navidad_modelo_01;
```

Una sola sentencia sin entrar en la consola:

```powershell
docker exec -it $c mysql -uad_user -pad_pass ad_ud2 -e "SELECT * FROM club;"
```

### Copia de seguridad de una base

```powershell
docker exec $c sh -c "mysqldump -uroot -proot_clase navidad_modelo_01 > /tmp/copia.sql"
docker cp "${c}:/tmp/copia.sql" .\copia.sql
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
