
package com.marcos.aad.repository;

import com.marcos.aad.config.PostgresqlDriver;
import com.marcos.aad.model.Product;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ProductRepository
        implements CrudRepository<Product, Integer> {

    private final PostgresqlDriver postgresqlDriver;

    @Override
    public Product create(Product product) {

        String sql = """
                INSERT INTO producto (sku, nombre, precio)
                VALUES (?, ?, ?)
                """;

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, product.sku());
            ps.setString(2, product.name());
            ps.setBigDecimal(3, product.price());

            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return new Product(
                            rs.getInt(1),
                            product.sku(),
                            product.name(),
                            product.price()
                    );
                }
            }

            throw new IllegalStateException("No se ha generado el ID");

        } catch (SQLException e) {
            throw new RuntimeException("Error creando producto", e);
        }
    }

    @Override
    public Product findById(Integer id) {

        String sql = """
                SELECT * FROM producto
                WHERE id_producto = ?
                """;

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return mapProduct(rs);
                }
            }

            return null;

        } catch (SQLException e) {
            throw new RuntimeException("Error buscando producto", e);
        }
    }

    @Override
    public List<Product> findAll() {

        String sql = "SELECT * FROM producto";

        List<Product> products = new ArrayList<>();

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                products.add(mapProduct(rs));
            }

            return products;

        } catch (SQLException e) {
            throw new RuntimeException("Error consultando productos", e);
        }
    }

    @Override
    public boolean update(Product product) {

        String sql = """
                UPDATE producto
                SET sku = ?, nombre = ?, precio = ?
                WHERE id_producto = ?
                """;

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, product.sku());
            ps.setString(2, product.name());
            ps.setBigDecimal(3, product.price());
            ps.setInt(4, product.id());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new RuntimeException("Error actualizando producto", e);
        }
    }

    @Override
    public boolean delete(Integer id) {

        String sql = """
                DELETE FROM producto
                WHERE id_producto = ?
                """;

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new RuntimeException("Error eliminando producto", e);
        }
    }

    private Product mapProduct(ResultSet rs) throws SQLException {

        return new Product(
                rs.getInt("id_producto"),
                rs.getString("sku"),
                rs.getString("nombre"),
                rs.getBigDecimal("precio")
        );
    }
}
  