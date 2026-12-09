package es.curso.ad.componente;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class RepositorioMysql implements RepositorioJuguetes {

    private final String url;
    private final String usuario;
    private final String clave;

    public RepositorioMysql(String url, String usuario, String clave) {
        this.url = url;
        this.usuario = usuario;
        this.clave = clave;
    }

    private Connection abrir() throws SQLException {
        return DriverManager.getConnection(url, usuario, clave);
    }

    @Override
    public List<Juguete> juguetesDisponibles(int stockMinimo, BigDecimal precioMaximo) throws SQLException {
        if (stockMinimo < 1) {
            throw new IllegalArgumentException("Stock mínimo no válido");
        }
        if (precioMaximo == null) {
            throw new IllegalArgumentException("Precio máximo no puede estar vacio");
        }
        if (precioMaximo.signum() <= 0) {
            throw new IllegalArgumentException("Precio máximo no puede ser negativo");
        }

        List<Juguete> resultado = new ArrayList<>();
        String sql = "SELECT id, nombre, precio, stock, categoria_id FROM producto "
                + "WHERE stock >= ? and precio <= ? ORDER BY precio, nombre";
        try (Connection con = DriverManager.getConnection(url, usuario, clave); PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, stockMinimo);
            st.setBigDecimal(2, precioMaximo);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    resultado.add(new Juguete(
                            rs.getInt("id"),
                            rs.getString("nombre"),
                            rs.getBigDecimal("precio"),
                            rs.getInt("stock"),
                            rs.getInt("categoria_id")));
                }
            }
        }
        return resultado;

    }

    @Override
    public List<ResumenCategoria> resumenCategorias() throws SQLException {
        String sql = "SELECT c.id, c.nombre, COUNT(p.id) AS total "
                + "FROM categoria c LEFT JOIN producto p ON p.categoria_id = c.id "
                + "GROUP BY c.id, c.nombre ORDER BY c.nombre";
        List<ResumenCategoria> resultado = new ArrayList<>();
        try (Connection con = abrir(); PreparedStatement st = con.prepareStatement(sql); ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                resultado.add(new ResumenCategoria(
                        rs.getInt("id"),
                        rs.getString("nombre"),
                        rs.getLong("total")));
            }
        }
        return resultado;
    }
}
