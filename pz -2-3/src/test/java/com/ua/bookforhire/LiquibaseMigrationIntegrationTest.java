package com.ua.bookforhire;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Перевірка міграцій Liquibase на чистій БД: журнал changeSet'ів, таблиця, view і функція.
 * (Кількість книг тут не перевіряється: інші тести чистять таблицю — вони автономні.)
 */
class LiquibaseMigrationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void allChangeSetsAppliedInOrder() {
        List<String> ids = jdbc.queryForList(
                "SELECT id FROM databasechangelog ORDER BY orderexecuted", String.class);

        assertThat(ids).containsExactly(
                "001-create-books",
                "002-seed-books",
                "003-seed-more-books",
                "004-create-discounted-view",
                "004-create-count-function");
    }

    @Test
    void seedChangeSetsWereExecuted() {
        List<String> execTypes = jdbc.queryForList(
                "SELECT exectype FROM databasechangelog WHERE id IN ('002-seed-books', '003-seed-more-books')",
                String.class);

        assertThat(execTypes).hasSize(2).containsOnly("EXECUTED");
    }

    @Test
    void booksTableHasExpectedColumns() {
        List<String> columns = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'books'",
                String.class);

        assertThat(columns).containsExactlyInAnyOrder(
                "id", "title", "author", "price", "publish_year", "genre", "cover_url", "description");
    }

    @Test
    void discountedViewAndCountFunctionExist() {
        Integer views = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.views WHERE table_name = 'books_discounted'",
                Integer.class);
        Integer functions = jdbc.queryForObject(
                "SELECT count(*) FROM pg_proc WHERE proname = 'count_books_by_author'", Integer.class);

        assertThat(views).isEqualTo(1);
        assertThat(functions).isEqualTo(1);
    }
}
