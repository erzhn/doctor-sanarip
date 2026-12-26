package com.telemedicine.system;

import com.zaxxer.hikari.HikariDataSource;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Основа интеграционных тестов: приложение целиком и настоящий PostgreSQL,
 * который запускается вместе с тестами. Рабочая база не используется.
 */
@SpringBootTest(properties = {
        "app.security.encryption-key=test-encryption-key",
        "app.security.jwt-secret=test-jwt-secret-with-enough-length-0123456789",
        "app.admin.username=", "app.admin.password="})
@AutoConfigureMockMvc
@Import({IntegrationTest.Database.class, Fixtures.class})
abstract class IntegrationTest {

    @Autowired
    protected Fixtures given;

    @Autowired
    protected MockMvc mvc;

    @TestConfiguration
    static class Database {

        @Bean(destroyMethod = "close")
        EmbeddedPostgres embeddedPostgres() throws IOException {
            Path root = Files.createDirectories(asciiDirectory().resolve("doctor-sanarip-test-db"));
            return EmbeddedPostgres.builder()
                    .setOverrideWorkingDirectory(root.toFile())
                    .setDataDirectory(Files.createTempDirectory(root, "data-"))
                    // Регистр кириллицы в поиске не должен зависеть от языка ОС
                    .setLocaleConfig("locale", "C")
                    .setLocaleConfig("locale-provider", "builtin")
                    .setLocaleConfig("builtin-locale", "C.UTF-8")
                    .setServerConfig("fsync", "off")
                    .start();
        }

        /** Те же настройки соединений, что и в работе, но адрес всегда временной базы. */
        @Bean
        @ConfigurationProperties("spring.datasource.hikari")
        HikariDataSource dataSource(EmbeddedPostgres postgres) {
            HikariDataSource dataSource = new HikariDataSource();
            dataSource.setJdbcUrl(postgres.getJdbcUrl("postgres", "postgres"));
            return dataSource;
        }

        /** initdb не работает, если в пути к нему есть кириллица, а папка проекта или профиля может быть такой. */
        private static Path asciiDirectory() {
            return Stream.of(System.getProperty("java.io.tmpdir"), Path.of("target").toAbsolutePath().toString(), System.getenv("PUBLIC"))
                    .filter(path -> path != null && path.chars().allMatch(c -> c < 128))
                    .findFirst()
                    .map(Path::of)
                    .orElseThrow(() -> new IllegalStateException(
                            "Нужна папка с латинским путём: mvn test -DargLine=-Djava.io.tmpdir=C:/tmp"));
        }
    }
}
