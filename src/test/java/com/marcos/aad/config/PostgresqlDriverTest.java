package com.marcos.aad.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class PostgresqlDriverTest {

    @Autowired
    private PostgresqlDriver postgresqlDriver;

    @Test
    void testConnection() throws SQLException {

        try (Connection conn = postgresqlDriver.getConnection()) {

            assertTrue(conn.isValid(5));

        }
    }

    @Test
    void testTransaction() throws SQLException {

        Connection conn = postgresqlDriver.beginTransaction();

        try {

            assertFalse(conn.getAutoCommit());

            postgresqlDriver.rollback();

        } finally {

            postgresqlDriver.endTransaction();

        }

        assertTrue(conn.isClosed());
    }
}