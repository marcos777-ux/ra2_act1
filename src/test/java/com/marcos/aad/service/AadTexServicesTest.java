package com.marcos.aad.service;

import com.marcos.aad.config.PostgresqlDriver;
import com.marcos.aad.model.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Suite 2: Evaluación Completa de Lógica de Negocio y Transacciones ACID")
public class AadTexServicesTest {

    private Store activeStore;
    private Product activeProduct1;
    private Product activeProduct2;
    private final List<Integer> storeIds = new ArrayList<>();
    private final List<Integer> productIds = new ArrayList<>();

    @Autowired private PostgresqlDriver postgresqlDriver;
    @Autowired private StoreService storeService;
    @Autowired private ProductService productService;
    @Autowired private SaleService saleService;

    @Test
    @Order(1)
    @DisplayName("01. StoreService: Métodos de Negocio y Gestión de Tiendas")
    void testStoreServiceFullBusinessLogic() {
        String code = "SVC-" + UUID.randomUUID().toString().substring(0, 12);
        Store store = Store.builder().code(code).name("Zara Sol Service")
                .country("España").region("EMEA").build();
        Store created = storeService.createStore(store);
        storeIds.add(created.id());
        assertNotNull(created.id());
        Store fetched = storeService.getStoreById(created.id());
        assertEquals("Zara Sol Service", fetched.name());
        List<Store> all = storeService.getAllStores();
        assertTrue(all.stream().anyMatch(s -> s.id().equals(created.id())));
        Store updatedData = Store.builder().id(created.id()).code(code)
                .name("Zara Sol Service Renovada").country("España").region("EMEA").build();
        assertTrue(storeService.updateStore(updatedData));
        activeStore = storeService.getStoreById(created.id());
        assertEquals("Zara Sol Service Renovada", activeStore.name());
    }

    @Test
    @Order(2)
    @DisplayName("02. ProductService: Métodos de Negocio y Catálogo de Productos")
    void testProductServiceFullBusinessLogic() {
        String sku1 = "SKU-SVC-1-" + System.currentTimeMillis();
        String sku2 = "SKU-SVC-2-" + System.currentTimeMillis();
        Product p1 = productService.createProduct(Product.builder().sku(sku1)
                .name("Abrigo Lana").price(new BigDecimal("120.00")).build());
        productIds.add(p1.id());
        Product p2 = productService.createProduct(Product.builder().sku(sku2)
                .name("Bufanda Sostenible").price(new BigDecimal("25.00")).build());
        productIds.add(p2.id());
        assertNotNull(p1.id());
        assertNotNull(p2.id());
        List<Product> catalog = productService.getAllProducts();
        assertTrue(catalog.size() >= 2);
        assertEquals(p1, productService.getProductById(p1.id()));
        assertTrue(productService.updateProduct(p2));
        activeProduct1 = p1;
        activeProduct2 = p2;
    }

    @Test
    @Order(3)
    @DisplayName("03. SaleService: Procesamiento Exitoso de Venta Transaccional (Commit ACID)")
    void testProcessSaleSuccessCommit() throws Exception {
        assertNotNull(activeStore);
        assertNotNull(activeProduct1);
        assertNotNull(activeProduct2);
        List<SaleDetail> details = List.of(
                SaleDetail.builder().productId(activeProduct1.id()).quantity(1).unitPrice(activeProduct1.price()).build(),
                SaleDetail.builder().productId(activeProduct2.id()).quantity(2).unitPrice(activeProduct2.price()).build());
        Sale sale = saleService.processSale(activeStore.id(), details);
        assertNotNull(sale.id(), "La venta debe haber sido persistida con ID asignado");
        assertEquals(0, new BigDecimal("170.00").compareTo(sale.total()));
        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM detalle_venta WHERE id_venta = ?")) {
            ps.setInt(1, sale.id());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(2, rs.getInt(1));
            }
        }
        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT total FROM venta WHERE id_venta = ?")) {
            ps.setInt(1, sale.id());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(0, new BigDecimal("170.00").compareTo(rs.getBigDecimal(1)));
            }
        }
    }

    @Test
    @Order(4)
    @DisplayName("04. SaleService: Prueba Crítica de Rollback Transaccional ante Fallo de Integridad")
    void testProcessSaleRollbackOnFailure() throws Exception {
        assertNotNull(activeStore);
        int salesCountBefore = countSalesInDb();
        int detailCountBefore = countDetailsInDb();
        Integer invalidProductId = 999999;
        // Garantiza que el identificador de prueba no exista incluso con datos previos.
        while (productService.getProductById(invalidProductId) != null) {
            invalidProductId--;
        }
        List<SaleDetail> invalidDetails = List.of(
                SaleDetail.builder().productId(activeProduct1.id()).quantity(1).unitPrice(activeProduct1.price()).build(),
                SaleDetail.builder().productId(invalidProductId).quantity(1).unitPrice(new BigDecimal("50.00")).build());
        RuntimeException error = assertThrows(RuntimeException.class,
                () -> saleService.processSale(activeStore.id(), invalidDetails));
        // Comprueba que se llegó al fallo SQL de clave foránea, no a otra validación previa.
        Throwable cause = error;
        boolean foreignKeyError = false;
        while (cause != null) {
            if (cause instanceof SQLException sqlError && "23503".equals(sqlError.getSQLState())) {
                foreignKeyError = true;
                break;
            }
            cause = cause.getCause();
        }
        assertTrue(foreignKeyError, "Debe producirse una violación de clave foránea (23503)");
        assertEquals(salesCountBefore, countSalesInDb(), "El rollback debe deshacer la cabecera");
        assertEquals(detailCountBefore, countDetailsInDb(), "El rollback debe deshacer todos los detalles");
    }

    @Test
    @Order(5)
    @DisplayName("05. SaleService: Validación de Invocación de Función PL/pgSQL de Totales por Tienda")
    void testGetTotalSalesByStore() {
        assertNotNull(activeStore);
        BigDecimal totalFacturado = saleService.getTotalSalesByStore(activeStore.id());
        assertNotNull(totalFacturado);
        assertTrue(totalFacturado.compareTo(BigDecimal.ZERO) > 0);
        assertEquals(0, new BigDecimal("170.00").compareTo(totalFacturado));
    }

    @Test
    @Order(6)
    @DisplayName("06. Validación de tienda y de detalles")
    void testInvalidSale() throws Exception {
        int before = countSalesInDb();
        assertThrows(IllegalArgumentException.class,
                () -> saleService.processSale(null, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> saleService.processSale(activeStore.id(), List.of()));
        assertEquals(before, countSalesInDb());
    }

    private int countSalesInDb() throws SQLException {
        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM venta WHERE id_tienda = ?")) {
            ps.setInt(1, activeStore.id());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    private int countDetailsInDb() throws SQLException {
        try (Connection conn = postgresqlDriver.getConnection();
             PreparedStatement ps = conn.prepareStatement("""
                     SELECT COUNT(*) FROM detalle_venta d JOIN venta v ON d.id_venta = v.id_venta
                     WHERE v.id_tienda = ?
                     """)) {
            ps.setInt(1, activeStore.id());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    @AfterAll
    void cleanUp() {
        storeIds.forEach(storeService::deleteStore);
        productIds.forEach(productService::deleteProduct);
    }
}
