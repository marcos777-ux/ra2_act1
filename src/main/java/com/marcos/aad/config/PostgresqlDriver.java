
package com.marcos.aad.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

@Slf4j
@Component
@RequiredArgsConstructor
public class PostgresqlDriver {

    private final DatabaseProperties databaseProperties;

    private final ThreadLocal<Connection> transactionConnection =
            new ThreadLocal<>();

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                databaseProperties.getUrl(),
                databaseProperties.getUsername(),
                databaseProperties.getPassword()
        );
    }

    @PostConstruct
    public void initializeDatabase() {
        executeScript("sql/ddl/01_schema.sql");
        executeScript("sql/ddl/02_procedures.sql");

        log.info("Base de datos inicializada correctamente");
    }

    private void executeScript(String path) {

        try (InputStream inputStream =
                     getClass().getClassLoader().getResourceAsStream(path);
             Connection conn = getConnection();
             Statement statement = conn.createStatement()) {

            if (inputStream == null) {
                throw new IOException("Fichero no encontrado: " + path);
            }

            String sql = new String(
                    inputStream.readAllBytes(),
                    StandardCharsets.UTF_8
            );

            statement.execute(sql);

            log.info("Script ejecutado: {}", path);

        } catch (IOException | SQLException e) {
            throw new IllegalStateException(
                    "Error ejecutando el script: " + path, e
            );
        }
    }

    public Connection beginTransaction() throws SQLException {

        if (transactionConnection.get() != null) {
            throw new IllegalStateException("Ya existe una transacción");
        }

        Connection conn = getConnection();

        try {
            conn.setAutoCommit(false);
            transactionConnection.set(conn);

            return conn;

        } catch (SQLException e) {
            try {
                conn.close();
            } catch (SQLException closeError) {
                e.addSuppressed(closeError);
            }

            throw e;
        }
    }

    private Connection getTransactionConnection() {

        Connection conn = transactionConnection.get();

        if (conn == null) {
            throw new IllegalStateException("No hay transacción activa");
        }

        return conn;
    }

    public void commit() throws SQLException {

        getTransactionConnection().commit();

        log.info("Transacción confirmada");
    }

    public void rollback() throws SQLException {

        getTransactionConnection().rollback();

        log.warn("Transacción revertida");
    }

    public void endTransaction() throws SQLException {

        Connection conn = transactionConnection.get();

        transactionConnection.remove();

        if (conn != null) {
            conn.close();
        }
    }
}
