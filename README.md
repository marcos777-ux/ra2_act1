# RA2_ACT1 — AadTex Store Persistence Engine

Proyecto de Acceso a Datos (AAD): manejo de conectores, persistencia relacional mediante JDBC puro y transacciones ACID. Implementación de la actividad RA2_ACT1 del curso 2026/27.

[Enunciado original](https://github.com/fencgut961/AAD_26_27/blob/main/RA2/act/ra2_act1_enunciado.md)

## Tecnologías

- Java 21, Spring Boot, Maven y Lombok.
- PostgreSQL 15 en Docker Compose y JDBC puro (`java.sql`).
- JUnit Jupiter mediante `spring-boot-starter-test`.
- No se utiliza JPA, Hibernate ni JdbcTemplate.

## Puesta en marcha

1. Abrir la carpeta `ra2_act1` como proyecto Maven en IntelliJ IDEA; seleccionar JDK 21 y habilitar el procesamiento de anotaciones de Lombok.
2. Iniciar Docker Desktop. Ejecutar `src/main/resources/docker-compose.yml` desde IntelliJ. Alternativa desde la raíz:

   ```sh
   docker compose -f src/main/resources/docker-compose.yml up -d
   ```

3. Esperar a que PostgreSQL esté listo. Parámetros de desarrollo: host `localhost`, puerto `5432`, base de datos `aadtex_db`, usuario `aadtex_user`, contraseña `aadtex_pass`. Deben coincidir con `application.yml`. Si existe otro PostgreSQL en Windows o WSL, resolver primero el conflicto de puerto.
4. Ejecutar `Ra2Act1Application` desde IntelliJ. `PostgresqlDriver` inicializa las tablas y la función SQL automáticamente al arrancar. Se puede inspeccionar el esquema `public` desde DBeaver.
5. Ejecutar todos los tests desde IntelliJ (clic derecho en `src/test/java` → Run All Tests) o desde la ventana Maven → Lifecycle → verify. Alternativa Windows:

   ```powershell
   .\mvnw.cmd clean verify
   ```

   En Linux/macOS: `./mvnw clean verify`. Si el IDE presenta el error de Guice del Maven 3.10, seleccionar Maven integrado 3.9.x; el wrapper se ha fijado a 3.9.11.

## Arquitectura

| Paquete | Responsabilidad |
| --- | --- |
| `config` | Propiedades YAML, conexiones, inicialización de SQL y transacciones manuales |
| `model` | Records inmutables con `@Builder`: Store, Product, Sale y SaleDetail |
| `repository` | Interfaz CRUD, SQL parametrizado, ResultSet, claves generadas, batch y CallableStatement |
| `service` | Gestión de tiendas, catálogo y coordinación de ventas |

`SaleService.processSale()` inicia una transacción, valida la tienda, calcula el total con `BigDecimal`, crea la cabecera e inserta el lote de detalles utilizando una misma conexión. Si todo funciona, ejecuta `commit()`; ante un error, `rollback()`. Al terminar, libera la conexión. La función `calcular_total_ventas_tienda` se invoca mediante `CallableStatement`.

## Pruebas

- `AadTexRepositoriesTest`: cinco pruebas de CRUD, parametrización y consulta de totales.
- `AadTexServicesTest`: seis pruebas de servicios, confirmación de una venta, rollback por violación de clave foránea, función almacenada y validaciones.
- Se conservan las pruebas incrementales de conexión, transacción, tiendas, productos y contexto de Spring. Total: 16 métodos anotados con `@Test`.

Las dos suites se basan en las del profesor. Se adaptan los paquetes a `com.marcos.aad`, los códigos de tienda a `VARCHAR(20)`, el identificador de producto inválido a `Integer`, el import de `PreparedStatement` y las consultas de `sales`/`sale_details` a `venta`/`detalle_venta` con sus columnas españolas. Se refuerzan las comprobaciones del CRUD, el rollback (cabecera y detalles) y la limpieza de los datos propios de prueba. No se modifican las restricciones del esquema ni se eliminan las aserciones esenciales de las suites originales.

## Estado de verificación

Las pruebas incrementales de conexión, transacción, tiendas y productos se habían ejecutado correctamente en el equipo de desarrollo antes de completar la actividad. Para esta versión final se realizó una comprobación de sintaxis y tipos de los repositorios, servicios y pruebas con Java 21, usando clases previamente compiladas del proyecto y sustitutos temporales de dependencias no disponibles. No equivale a compilar el proyecto real con Maven ni a ejecutar las pruebas contra PostgreSQL. El entorno de empaquetado no pudo descargar Maven ni dispone de Docker/PostgreSQL: es necesario ejecutar `clean verify` o todos los tests en IntelliJ antes de entregar y comprobar que no haya fallos. No se incluyen resultados de pruebas ficticios.

Se conserva la versión Spring Boot 4.2.0 del proyecto de partida, que en el entorno del alumno estaba resolviendo JUnit Jupiter 6.1.3. El enunciado menciona JUnit 5; las pruebas utilizan su API habitual de Jupiter, pero la versión efectiva se mantiene para evitar alterar un entorno previamente funcional.
