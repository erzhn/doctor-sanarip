package com.telemedicine.system.migration;

import com.telemedicine.system.security.EncryptedStringConverter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import lombok.RequiredArgsConstructor;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

/**
 * Шифрует рецепты и переписку, которые прежние версии сохраняли открытым текстом.
 * Написана на Java, потому что ключ шифрования есть только у приложения. При ошибке база остаётся прежней.
 */
@Component
@RequiredArgsConstructor
public class V4__Encrypt_prescriptions_and_chat extends BaseJavaMigration {

    private static final int BATCH = 500;

    private final EncryptedStringConverter converter;

    @Override
    public void migrate(Context context) throws SQLException {
        Connection connection = context.getConnection();
        requireSameKey(connection);
        try (Statement statement = connection.createStatement()) {
            // Зашифрованный текст длиннее исходного
            statement.execute("ALTER TABLE prescriptions ALTER COLUMN dosage TYPE TEXT, ALTER COLUMN instructions TYPE TEXT");
        }
        encrypt(connection, "prescriptions", "dosage");
        encrypt(connection, "prescriptions", "instructions");
        encrypt(connection, "chat_messages", "message");
    }

    /** С чужим ключом рецепты зашифровались бы так, что прочитать их вместе с диагнозами было бы нельзя. */
    private void requireSameKey(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet record = statement.executeQuery("SELECT diagnosis FROM medical_records LIMIT 1")) {
            if (record.next()) {
                converter.convertToEntityAttribute(record.getString(1));
            }
        }
    }

    private void encrypt(Connection connection, String table, String column) throws SQLException {
        try (Statement select = connection.createStatement();
             PreparedStatement update = connection.prepareStatement(
                     "UPDATE %s SET %s = ? WHERE id = ?".formatted(table, column))) {
            select.setFetchSize(BATCH);
            try (ResultSet rows = select.executeQuery(
                    "SELECT id, %2$s FROM %1$s WHERE %2$s IS NOT NULL".formatted(table, column))) {
                int waiting = 0;
                while (rows.next()) {
                    update.setString(1, converter.convertToDatabaseColumn(rows.getString(2)));
                    update.setLong(2, rows.getLong(1));
                    update.addBatch();
                    if (++waiting % BATCH == 0) {
                        update.executeBatch();
                    }
                }
                update.executeBatch();
            }
        }
    }
}
