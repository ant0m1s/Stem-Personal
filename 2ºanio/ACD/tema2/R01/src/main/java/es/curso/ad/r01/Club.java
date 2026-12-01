package es.curso.ad.r01;

import java.math.BigDecimal;

public record Club(int id, String nombre, String ciudad,
                   BigDecimal presupuesto) { }
