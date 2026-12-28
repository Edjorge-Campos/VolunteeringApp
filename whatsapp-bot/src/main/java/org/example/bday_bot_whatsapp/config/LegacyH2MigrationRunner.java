package org.example.bday_bot_whatsapp.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
@ConditionalOnProperty(name = "app.legacy-h2-migration.enabled", havingValue = "true")
public class LegacyH2MigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LegacyH2MigrationRunner.class);
    private static final List<String> TABLES = List.of(
            "aniversariantes",
            "execucoes_aniversario",
            "mensagens_processadas"
    );

    private final DataSource targetDataSource;
    private final String sourceUrl;

    public LegacyH2MigrationRunner(
            DataSource targetDataSource,
            @Value("${app.legacy-h2-migration.url:}") String sourceUrl
    ) {
        this.targetDataSource = targetDataSource;
        this.sourceUrl = sourceUrl;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (sourceUrl == null || sourceUrl.isBlank()) {
            throw new IllegalStateException(
                    "A migração legada está ativa, mas app.legacy-h2-migration.url não foi definida."
            );
        }

        try (Connection source = DriverManager.getConnection(sourceUrl);
             Connection target = targetDataSource.getConnection()) {
            for (String table : TABLES) {
                migrateTable(source, target, table);
            }
        }
    }

    private void migrateTable(Connection source, Connection target, String table) throws SQLException {
        List<String> columns = sharedColumns(source.getMetaData(), target.getMetaData(), table);
        if (columns.isEmpty()) {
            log.info("Tabela {} ausente na base H2 legada; nada a importar.", table);
            return;
        }

        String columnList = String.join(", ", columns);
        String placeholders = String.join(", ", columns.stream().map(ignored -> "?").toList());
        String selectSql = "SELECT " + columnList + " FROM " + table;
        String insertSql = "INSERT INTO " + table + " (" + columnList + ") VALUES ("
                + placeholders + ") ON CONFLICT DO NOTHING";

        target.setAutoCommit(false);
        int read = 0;
        int inserted = 0;
        try (Statement query = source.createStatement();
             ResultSet rows = query.executeQuery(selectSql);
             PreparedStatement insert = target.prepareStatement(insertSql)) {
            while (rows.next()) {
                for (int i = 0; i < columns.size(); i++) {
                    insert.setObject(i + 1, rows.getObject(i + 1));
                }
                insert.addBatch();
                read++;
            }
            for (int result : insert.executeBatch()) {
                if (result > 0 || result == Statement.SUCCESS_NO_INFO) {
                    inserted++;
                }
            }
            target.commit();
            log.info(
                    "Tabela legada {}: {} linhas lidas, {} inseridas (conflitos preservados no destino).",
                    table,
                    read,
                    inserted
            );
        } catch (SQLException exception) {
            target.rollback();
            throw exception;
        } finally {
            target.setAutoCommit(true);
        }
    }

    private List<String> sharedColumns(
            DatabaseMetaData sourceMetadata,
            DatabaseMetaData targetMetadata,
            String table
    ) throws SQLException {
        Set<String> sourceColumns = readColumns(sourceMetadata, table.toUpperCase(Locale.ROOT));
        Set<String> targetColumns = readColumns(targetMetadata, table);
        List<String> common = new ArrayList<>();
        for (String column : sourceColumns) {
            if (targetColumns.contains(column)) {
                common.add(column);
            }
        }
        return common;
    }

    private Set<String> readColumns(DatabaseMetaData metadata, String table) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (ResultSet result = metadata.getColumns(null, null, table, null)) {
            while (result.next()) {
                columns.add(result.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
            }
        }
        return columns;
    }
}
