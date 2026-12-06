package com.marcos.aad.repository;

import com.marcos.aad.model.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Suite 1: Evaluación Completa de Repositorios JDBC (CRUD + SQL)")
public class AadTexRepositoriesTest {

    private Store testStore;
    private Product testProduct;
    private final List<Integer> storeIds = new ArrayList<>();
    private final List<Integer> productIds = new ArrayList<>();

    @Autowired private StoreRepository storeRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SaleRepository saleRepository;

    private String code(String prefix) {
        return prefix + UUID.randomUUID().toString().substring(0, 12);
    }

    private Store createStore(Store store) {
        Store created = storeRepository.create(store);
        storeIds.add(created.id());
        return created;
    }

    @Test
    @Order(1)
    @DisplayName("01. StoreRepository: CREATE y FIND_BY_ID")
    void testStoreCreateAndFindById() {
        String uniqueCode = code("REPO-");
        Store store = Store.builder().code(uniqueCode).name("Tienda Repo Test")
                .country("España").region("EMEA").build();
        Store created = createStore(store);
        assertNotNull(created.id(), "La tienda creada debe devolver su ID primario autonumérico");
        assertEquals(uniqueCode, created.code());
        Store fetched = storeRepository.findById(created.id());
        assertNotNull(fetched, "Debe encontrar la tienda por su ID");
        assertEquals("Tienda Repo Test", fetched.name());
        testStore = created;
    }

    @Test
    @Order(2)
    @DisplayName("02. StoreRepository: FIND_ALL, UPDATE y DELETE")
    void testStoreFindAllUpdateAndDelete() {
        List<Store> stores = storeRepository.findAll();
        assertFalse(stores.isEmpty(), "La lista de tiendas no debe estar vacía");
        Store toUpdate = Store.builder().id(testStore.id()).code(testStore.code())
                .name("Tienda Repo Actualizada").country("Francia").region("EMEA").build();
        assertTrue(storeRepository.update(toUpdate));
        Store fetchedAfterUpdate = storeRepository.findById(testStore.id());
        assertEquals("Tienda Repo Actualizada", fetchedAfterUpdate.name());
        assertEquals("Francia", fetchedAfterUpdate.country());
        Store dummyStore = createStore(Store.builder().code(code("DUMMY-"))
                .name("Tienda Borrado").country("España").region("EMEA").build());
        assertTrue(storeRepository.delete(dummyStore.id()));
        assertNull(storeRepository.findById(dummyStore.id()));
        assertFalse(storeRepository.delete(dummyStore.id()));
    }

    @Test
    @Order(3)
    @DisplayName("03. ProductRepository: CREATE, FIND_BY_ID, FIND_ALL, UPDATE y DELETE")
    void testProductFullCrud() {
        String sku = "SKU-REPO-" + System.currentTimeMillis();
        Product product = Product.builder().sku(sku).name("Camisa Repo Test")
                .price(new BigDecimal("49.95")).build();
        Product created = productRepository.create(product);
        productIds.add(created.id());
        assertNotNull(created.id(), "El producto creado debe poseer ID");
        Product fetched = productRepository.findById(created.id());
        assertEquals("Camisa Repo Test", fetched.name());
        List<Product> products = productRepository.findAll();
        assertTrue(products.stream().anyMatch(p -> p.id().equals(created.id())));
        Product updatedProduct = Product.builder().id(created.id()).sku(sku)
                .name("Camisa Repo Modificada").price(new BigDecimal("59.95")).build();
        assertTrue(productRepository.update(updatedProduct));
        assertEquals(new BigDecimal("59.95"), productRepository.findById(created.id()).price());
        testProduct = created;
        // El enunciado anuncia DELETE pero no lo ejecuta: se prueba con un producto auxiliar.
        Product dummy = productRepository.create(Product.builder().sku(code("DUMMY-"))
                .name("Producto auxiliar").price(new BigDecimal("1.00")).build());
        productIds.add(dummy.id());
        assertTrue(productRepository.delete(dummy.id()));
        assertNull(productRepository.findById(dummy.id()));
        assertFalse(productRepository.delete(dummy.id()));
    }

    @Test
    @Order(4)
    @DisplayName("04. Prevención de SQL Injection mediante PreparedStatement")
    void testSqlInjectionProtectionInRepo() {
        String maliciousInput = "' OR '1'='1";
        Store maliciousStore = Store.builder().code(code("SQLI-"))
                .name(maliciousInput).country("España").region("EMEA").build();
        Store created = createStore(maliciousStore);
        assertNotNull(created.id());
        Store fetched = storeRepository.findById(created.id());
        assertEquals(maliciousInput, fetched.name(), "El texto debe persistirse como un valor literal");
    }

    @Test
    @Order(5)
    @DisplayName("05. SaleRepository: CREATE, FIND_BY_ID, FIND_ALL, UPDATE y DELETE")
    void testSaleRepositoryOperations() {
        assertNotNull(testStore);
        assertNotNull(testProduct);
        Sale saleHeader = Sale.builder().storeId(testStore.id())
                .total(new BigDecimal("99.90")).build();
        Sale createdSale = saleRepository.create(saleHeader);
        assertNotNull(createdSale.id());
        Sale fetchedSale = saleRepository.findById(createdSale.id());
        assertNotNull(fetchedSale);
        assertNotNull(fetchedSale.saleDate());
        List<Sale> allSales = saleRepository.findAll();
        assertTrue(allSales.stream().anyMatch(s -> s.id().equals(createdSale.id())));
        Sale updatedSale = Sale.builder().id(createdSale.id()).storeId(testStore.id())
                .total(new BigDecimal("120.00")).build();
        assertTrue(saleRepository.update(updatedSale));
        Sale updated = saleRepository.findById(createdSale.id());
        assertEquals(0, new BigDecimal("120.00").compareTo(updated.total()));
        assertEquals(fetchedSale.saleDate(), updated.saleDate());
        assertEquals(0, new BigDecimal("120.00").compareTo(
                saleRepository.calculateTotalSalesByStore(testStore.id())));
        assertTrue(saleRepository.delete(createdSale.id()));
        assertNull(saleRepository.findById(createdSale.id()));
        assertFalse(saleRepository.delete(createdSale.id()));
        assertEquals(0, BigDecimal.ZERO.compareTo(saleRepository.calculateTotalSalesByStore(testStore.id())));
    }

    @AfterAll
    void cleanUp() {
        // Solo se eliminan registros creados por esta suite.
        storeIds.forEach(storeRepository::delete);
        productIds.forEach(productRepository::delete);
    }
}
