package com.telemedicine.system;

import com.telemedicine.system.migration.V4__Encrypt_prescriptions_and_chat;
import com.telemedicine.system.security.EncryptedStringConverter;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Обновление базы, в которой уже есть данные прежней версии. */
class MigrationTest extends IntegrationTest {

    private static int databases;

    @Autowired
    private EmbeddedPostgres postgres;
    @Autowired
    private EncryptedStringConverter converter;
    @Autowired
    private V4__Encrypt_prescriptions_and_chat encryption;
    @Autowired
    private JdbcTemplate jdbc;

    private DataSource dataSource;
    private JdbcTemplate old;

    @BeforeEach
    void createDatabaseOfPreviousVersion() {
        String name = "old_version_" + ++databases;
        jdbc.execute("create database " + name);
        dataSource = postgres.getDatabase("postgres", name);
        flyway("3").migrate();
        old = new JdbcTemplate(dataSource);
        old.execute("""
                insert into users (username, password, role, full_name, created_at) values
                    ('p', 'x', 'PATIENT', 'Пациент', now()), ('d', 'x', 'DOCTOR', 'Врач', now());
                insert into doctors (user_id, specialty_id) values (2, 1);
                insert into appointments (patient_id, doctor_id, date_time, status, created_at) values (1, 1, now(), 'COMPLETED', now());
                insert into prescriptions (appointment_id, medicine_id, dosage, instructions, created_at, valid_until)
                    values (1, 1, '2 раза в день', repeat('я', 500), now(), now()), (1, 2, 'На ночь', null, now(), now());
                insert into chat_messages (appointment_id, sender_id, message, created_at)
                    select 1, 1, 'Сообщение ' || n, now() from generate_series(1, 1201) n;
                """);
    }

    @Test
    void oldPrescriptionsAndMessagesAreEncrypted() {
        old.update("insert into medical_records (appointment_id, diagnosis, created_at, updated_at) values (1, ?, now(), now())",
                converter.convertToDatabaseColumn("Ринит"));
        flyway("latest").migrate();

        assertThat(old.queryForList("select dosage from prescriptions order by id", String.class))
                .allMatch(value -> value.startsWith("v1:"))
                .extracting(converter::convertToEntityAttribute).containsExactly("2 раза в день", "На ночь");
        assertThat(old.queryForList("select instructions from prescriptions order by id", String.class))
                .extracting(converter::convertToEntityAttribute).containsExactly("я".repeat(500), null);
        assertThat(old.queryForList("select message from chat_messages order by id", String.class)).hasSize(1201)
                .allMatch(value -> value.startsWith("v1:"))
                .extracting(converter::convertToEntityAttribute).startsWith("Сообщение 1").endsWith("Сообщение 1201");
    }

    @Test
    void wrongKeyLeavesDatabaseUnchanged() {
        // Настоящий диагноз зашифрован другим ключом
        old.update("insert into medical_records (appointment_id, diagnosis, created_at, updated_at) values (1, ?, now(), now())",
                "v1:" + "A".repeat(80));
        assertThatThrownBy(() -> flyway("latest").migrate()).isInstanceOf(FlywayException.class)
                .hasStackTraceContaining("проверьте ENCRYPTION_KEY");
        assertThat(old.queryForObject("select dosage from prescriptions where id = 1", String.class)).isEqualTo("2 раза в день");
    }

    private Flyway flyway(String target) {
        return Flyway.configure().dataSource(dataSource).javaMigrations(encryption).target(target).load();
    }
}
