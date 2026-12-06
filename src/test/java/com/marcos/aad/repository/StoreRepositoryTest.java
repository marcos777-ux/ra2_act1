
package com.marcos.aad.repository;

import com.marcos.aad.model.Store;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class StoreRepositoryTest {

    @Autowired
    private StoreRepository storeRepository;

    @Test
    void testCrud() {

        Store store = Store.builder()
                .code("T-" + System.currentTimeMillis())
                .name("Zara Huelva")
                .country("España")
                .region("EMEA")
                .build();

        // CREATE
        Store created = storeRepository.create(store);
        assertNotNull(created.id());

        try {

            // FIND BY ID
            Store found = storeRepository.findById(created.id());
            assertEquals("Zara Huelva", found.name());

            // FIND ALL
            assertTrue(storeRepository.findAll().contains(created));

            // UPDATE
            Store updated = Store.builder()
                    .id(created.id())
                    .code(created.code())
                    .name("Zara Sevilla")
                    .country("España")
                    .region("EMEA")
                    .build();

            assertTrue(storeRepository.update(updated));

            assertEquals(
                    "Zara Sevilla",
                    storeRepository.findById(created.id()).name()
            );

        } finally {

            // DELETE
            assertTrue(storeRepository.delete(created.id()));
        }

        assertNull(storeRepository.findById(created.id()));
    }
}
