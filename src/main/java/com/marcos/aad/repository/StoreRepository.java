
package com.marcos.aad.repository;

import com.marcos.aad.config.PostgresqlDriver;
import com.marcos.aad.model.Store;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class StoreRepository implements CrudRepository<Store, Integer> {

    private final PostgresqlDriver postgresqlDriver;

    @Override
    public Store create(Store store) {

        String sql = """
                INSERT INTO tienda (codigo, nombre, pais, region)
                VALUES (?, ?, ?, ?)
                """;

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, store.code());
            ps.setString(2, store.name());
            ps.setString(3, store.country());
            ps.setString(4, store.region());

            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {

                if (rs.next()) {
                    return new Store(
                            rs.getInt(1),
                            store.code(),
                            store.name(),
                            store.country(),
                            store.region()
                    );
                }
            }

            throw new IllegalStateException("No se ha generado el ID");

        } catch (SQLException e) {
            throw new RuntimeException("Error creando tienda", e);
        }
    }

    @Override
    public Store findById(Integer id) {
        try (Connection conn = postgresqlDriver.getConnection()) {
            return findById(conn, id);
        } catch (SQLException e) {
            throw new RuntimeException("Error buscando tienda", e);
        }
    }

    // La conexión pertenece al servicio cuando existe una transacción.
    public Store findById(Connection conn, Integer id) throws SQLException {
        String sql = "SELECT * FROM tienda WHERE id_tienda = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapStore(rs) : null;
            }
        }
    }

    @Override
    public List<Store> findAll() {

        String sql = "SELECT * FROM tienda";

        List<Store> stores = new ArrayList<>();

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                stores.add(mapStore(rs));
            }

            return stores;

        } catch (SQLException e) {
            throw new RuntimeException("Error consultando tiendas", e);
        }
    }

    @Override
    public boolean update(Store store) {

        String sql = """
                UPDATE tienda
                SET codigo = ?, nombre = ?, pais = ?, region = ?
                WHERE id_tienda = ?
                """;

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, store.code());
            ps.setString(2, store.name());
            ps.setString(3, store.country());
            ps.setString(4, store.region());
            ps.setInt(5, store.id());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new RuntimeException("Error actualizando tienda", e);
        }
    }

    @Override
    public boolean delete(Integer id) {

        String sql = """
                DELETE FROM tienda
                WHERE id_tienda = ?
                """;

        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new RuntimeException("Error eliminando tienda", e);
        }
    }

    private Store mapStore(ResultSet rs) throws SQLException {

        return new Store(
                rs.getInt("id_tienda"),
                rs.getString("codigo"),
                rs.getString("nombre"),
                rs.getString("pais"),
                rs.getString("region")
        );
    }
}
