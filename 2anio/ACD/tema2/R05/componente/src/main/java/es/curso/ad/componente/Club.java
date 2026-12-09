package es.curso.ad.componente;

// R05 · Ejercicio 1a: añade aquí el campo BigDecimal presupuesto

import java.math.BigDecimal;

public record Club(int id, String nombre, String ciudad, BigDecimal presupuesto) { }
