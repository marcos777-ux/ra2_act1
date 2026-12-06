package com.marcos.aad.service;

import com.marcos.aad.config.PostgresqlDriver;
import com.marcos.aad.model.Sale;
import com.marcos.aad.model.SaleDetail;
import com.marcos.aad.repository.SaleRepository;
import com.marcos.aad.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SaleService {

    private final PostgresqlDriver postgresqlDriver;
    private final StoreRepository storeRepository;
    private final SaleRepository saleRepository;

    public Sale processSale(Integer storeId, List<SaleDetail> details) {
        Connection conn;
        try {
            conn = postgresqlDriver.beginTransaction();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo iniciar la transacción", e);
        }

        Throwable failure = null;
        try {
            if (storeId == null || storeRepository.findById(conn, storeId) == null) {
                throw new IllegalArgumentException("La tienda no existe: " + storeId);
            }
            if (details == null || details.isEmpty()) {
                throw new IllegalArgumentException("La venta debe tener al menos un detalle");
            }

            BigDecimal total = BigDecimal.ZERO;
            for (SaleDetail detail : details) {
                if (detail == null || detail.productId() == null
                        || detail.quantity() == null || detail.quantity() <= 0
                        || detail.unitPrice() == null || detail.unitPrice().signum() <= 0) {
                    throw new IllegalArgumentException("Detalle de venta no válido");
                }
                total = total.add(detail.unitPrice().multiply(BigDecimal.valueOf(detail.quantity())));
            }

            Sale sale = saleRepository.createHeader(conn, Sale.builder()
                    .storeId(storeId)
                    .total(total)
                    .build());
            saleRepository.createDetails(conn, sale.id(), details);
            postgresqlDriver.commit();
            return sale;
        } catch (SQLException | RuntimeException | Error e) {
            failure = e;
            try {
                postgresqlDriver.rollback();
            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            if (e instanceof Error error) {
                throw error;
            }
            if (e instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("Error procesando venta", e);
        } finally {
            try {
                postgresqlDriver.endTransaction();
            } catch (SQLException closeError) {
                if (failure != null) {
                    failure.addSuppressed(closeError);
                } else {
                    // El commit ya se completó: no informar al cliente de una venta fallida.
                    log.error("Venta confirmada, pero falló el cierre de la conexión", closeError);
                }
            }
        }
    }

    public BigDecimal getTotalSalesByStore(Integer storeId) {
        return saleRepository.calculateTotalSalesByStore(storeId);
    }
}
