package com.ua.bookforhire;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Перевірка міграцій Liquibase на чистій БД: журнал changeSet'ів, схема після 005/006,
 * тригер і GIN-індекс повнотекстового пошуку, view і функція.
 * (Кількість книг тут не перевіряється: інші тести чистять таблиці — вони автономні.)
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
                "004-create-count-function",
                "005-extract-authors",
                "006-full-text-search");
    }

    @Test
    void booksTable_hasAuthorIdAndSearchVector_insteadOfTextAuthor() {
        List<String> columns = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'books'",
                String.class);

        assertThat(columns).containsExactlyInAnyOrder(
                "id", "title", "author_id", "price", "publish_year", "genre", "cover_url",
                "description", "search_vector");
    }

    @Test
    void authorsTableExists() {
        List<String> columns = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'authors'",
                String.class);

        assertThat(columns).containsExactlyInAnyOrder("id", "name");
    }

    @Test
    void searchVectorHasTypeTsvector() {
        String type = jdbc.queryForObject(
                "SELECT data_type FROM information_schema.columns "
                        + "WHERE table_name = 'books' AND column_name = 'search_vector'", String.class);

        assertThat(type).isEqualTo("tsvector");
    }

    @Test
    void ftsTriggerAndGinIndexExist() {
        Integer triggers = jdbc.queryForObject(
                "SELECT count(*) FROM pg_trigger WHERE tgname = 'books_search_vector_trg'", Integer.class);
        String indexDef = jdbc.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE indexname = 'idx_books_search_vector'", String.class);

        assertThat(triggers).isEqualTo(1);
        assertThat(indexDef).containsIgnoringCase("USING gin");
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
