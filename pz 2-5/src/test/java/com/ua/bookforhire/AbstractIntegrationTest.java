package com.ua.bookforhire;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Базовий клас інтеграційних тестів: один спільний (singleton) контейнер PostgreSQL
 * на всі тестові класи.
 *
 * Контейнер стартує один раз (static-блок) і живе до кінця JVM; @DynamicPropertySource
 * прокидає його url/логін/пароль у datasource застосунку. Liquibase при старті контексту
 * накатує на цю порожню БД усі міграції — так тести заодно перевіряють, що схема
 * створюється «з нуля».
 *
 * Усі нащадки мають однакову конфігурацію, тож Spring перевикористовує ОДИН контекст.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }
}
