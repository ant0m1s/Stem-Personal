# R01 · JDBC, CRUD y consultas — soluciones

**Punto de partida:** T01. Proyecto Maven independiente (`es.curso.ad.r01`), mismo servidor MySQL `ad_ud2`.

## Código por ejercicio

1. `ClubDao.listarPorCiudad(String)`: consulta con `?`, `ORDER BY nombre`, devuelve `List<Club>` incluso si está vacía.
2. `JugadorDao.insertarJugador(String,int,int)`: `INSERT`, `RETURN_GENERATED_KEYS`. Las restricciones `fk_jugador_club` y `uq_dorsal_club` del SQL original rechazan los casos inválidos.
3. `ResumenClub` y `ClubDao.resumenes()`: `LEFT JOIN` + `GROUP BY`; `COUNT(j.id)` es 0 para un club sin jugadores.
4. `ClubDao.borrarControlado(int)`: `DELETE` condicionado por `NOT EXISTS` tanto en `jugador` como en `movimiento`. Los bloqueos y las FKs se vuelven a comprobar en MySQL.
5. `ClubDao.aumentarPresupuesto(int,BigDecimal)`: validación positiva y decimales, `UPDATE presupuesto = presupuesto + ?`, control de filas afectadas.

## Ejecución

1. Arranca MySQL con `docker compose up -d` dentro de `../../Infraestructura/mysql`.
2. Desde esta carpeta: `mvn clean compile exec:java`.
3. El `Main` muestra consultas y pruebas y elimina los registros temporales mediante `finally`. No modifica permanentemente los presupuestos originales.

## Casos de prueba

- Ej. 1: `Granada`, `Ciudad inventada`, `L'Escala` (comilla simple).
- Ej. 2: insertar un jugador en un club real; dorsal repetido en ese mismo club; club `99999`.
- Ej. 3: crear club vacío; debe aparecer con `totalJugadores = 0`.
- Ej. 4: ID `99999` (false), club 1 con jugadores (false), club temporal vacío (true).
- Ej. 5: `0` y `-1` → `IllegalArgumentException`; ID inexistente → false; `0.25` es exacto.

**Nota:** una violación FK suele producir `SQLState 23000` en MySQL; la restricción concreta y el número de error están disponibles en `SQLException`. En una ejecución concurrente, MySQL puede impedir un borrado aun cuando una comprobación previa no detectara referencias.
