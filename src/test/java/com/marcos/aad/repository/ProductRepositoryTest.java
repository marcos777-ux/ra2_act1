package com.marcos.aad.repository;

import com.marcos.aad.model.Product;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    @Test
    void testCrud() {

        Product product = Product.builder()
                .sku("SKU-" + System.currentTimeMillis())
                .name("Camiseta")
                .price(new BigDecimal("19.99"))
                .build();

        // CREATE
        Product created = productRepository.create(product);
        assertNotNull(created.id());

        try {

            // FIND BY ID
            Product found = productRepository.findById(created.id());
            assertEquals("Camiseta", found.name());

            // FIND ALL
            assertTrue(productRepository.findAll().contains(created));

            // UPDATE
            Product updated = Product.builder()
                    .id(created.id())
                    .sku(created.sku())
                    .name("Camiseta Premium")
                    .price(new BigDecimal("29.99"))
                    .build();

            assertTrue(productRepository.update(updated));

            assertEquals(
                    new BigDecimal("29.99"),
                    productRepository.findById(created.id()).price()
            );

        } finally {

            // DELETE
            assertTrue(productRepository.delete(created.id()));
        }

        assertNull(productRepository.findById(created.id()));
    }
}