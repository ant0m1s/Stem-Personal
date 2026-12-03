package es.curso.ad.r01;

// R01-Ejercicio3: Resultado de la consulta de resumen
// No es una fila de una tabla, sino el resultado de un cálculo (COUNT).
// long porque COUNT en MySQL devuelve BIGINT
public record ResumenClub(int id, String nombre, long totalJugadores) {

}
