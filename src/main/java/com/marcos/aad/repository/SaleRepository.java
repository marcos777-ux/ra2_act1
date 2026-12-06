package com.marcos.aad.repository;

import com.marcos.aad.config.PostgresqlDriver;
import com.marcos.aad.model.Sale;
import com.marcos.aad.model.SaleDetail;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class SaleRepository implements CrudRepository<Sale, Integer> {

    private final PostgresqlDriver postgresqlDriver;

    @Override
    public Sale create(Sale sale) {
        try (Connection conn = postgresqlDriver.getConnection()) {
            return createHeader(conn, sale);
        } catch (SQLException e) {
            throw new RuntimeException("Error creando venta", e);
        }
    }

    // No se cierra conn: pertenece a quien inició la transacción.
    public Sale createHeader(Connection conn, Sale sale) throws SQLException {
        String sql = """
                INSERT INTO venta (id_tienda, fecha_venta, total)
                VALUES (?, ?, ?)
                """;
        LocalDateTime date = sale.saleDate() == null
                ? LocalDateTime.now() : sale.saleDate();
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, sale.storeId());
            ps.setObject(2, date);
            ps.setBigDecimal(3, sale.total());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return new Sale(rs.getInt("id_venta"), sale.storeId(), date, sale.total());
                }
            }
            throw new SQLException("No se ha generado el ID de la venta");
        }
    }

    @Override
    public Sale findById(Integer id) {
        String sql = "SELECT * FROM venta WHERE id_venta = ?";
        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapSale(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error buscando venta", e);
        }
    }

    @Override
    public List<Sale> findAll() {
        String sql = "SELECT * FROM venta";
        List<Sale> sales = new ArrayList<>();
        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                sales.add(mapSale(rs));
            }
            return sales;
        } catch (SQLException e) {
            throw new RuntimeException("Error consultando ventas", e);
        }
    }

    @Override
    public boolean update(Sale sale) {
        String sql = """
                UPDATE venta
                SET id_tienda = ?, fecha_venta = COALESCE(CAST(? AS TIMESTAMP), fecha_venta), total = ?
                WHERE id_venta = ?
                """;
        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, sale.storeId());
            ps.setObject(2, sale.saleDate(), Types.TIMESTAMP);
            ps.setBigDecimal(3, sale.total());
            ps.setInt(4, sale.id());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error actualizando venta", e);
        }
    }

    @Override
    public boolean delete(Integer id) {
        String sql = "DELETE FROM venta WHERE id_venta = ?";
        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error eliminando venta", e);
        }
    }

    private Sale mapSale(ResultSet rs) throws SQLException {
        return new Sale(rs.getInt("id_venta"), rs.getInt("id_tienda"),
                rs.getObject("fecha_venta", LocalDateTime.class), rs.getBigDecimal("total"));
    }

    public void createDetails(Connection conn, Integer saleId, List<SaleDetail> details)
            throws SQLException {
        String sql = """
                INSERT INTO detalle_venta (id_venta, id_producto, cantidad, precio_unitario)
                VALUES (?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (SaleDetail detail : details) {
                ps.setInt(1, saleId);
                ps.setInt(2, detail.productId());
                ps.setInt(3, detail.quantity());
                ps.setBigDecimal(4, detail.unitPrice());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public BigDecimal calculateTotalSalesByStore(Integer storeId) {
        String sql = "{ ? = call calcular_total_ventas_tienda(?) }";
        try (Connection conn = postgresqlDriver.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {
            cs.registerOutParameter(1, Types.NUMERIC);
            cs.setInt(2, storeId);
            cs.execute();
            return cs.getBigDecimal(1);
        } catch (SQLException e) {
            throw new RuntimeException("Error calculando total de ventas", e);
        }
    }
}
