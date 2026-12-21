package com.campus.service.core.repository;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Standart JDBC baglanti yoneticisi.
 * Varsayilan olarak sifir kurulumlu kalici SQLite dosya veritabani kullanir.
 * Eski veritabani dosyalari icin eksik kolonlari otomatik olarak ALTER TABLE ile ekler.
 */
public class DatabaseManager {
    private final String jdbcUrl;
    private final String dbUser;
    private final String dbPassword;

    public DatabaseManager() {
        File dataDir = new File("data");
        if (!dataDir.exists()) {
            dataDir.mkdirs();
        }
        String envUrl = System.getenv("DB_URL");
        this.jdbcUrl = (envUrl != null && !envUrl.isBlank())
                ? envUrl
                : "jdbc:sqlite:./data/campus_service_db.sqlite";
        this.dbUser = System.getenv("DB_USER");
        this.dbPassword = System.getenv("DB_PASS");
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public Connection getConnection() throws SQLException {
        Connection conn;
        if (dbUser != null && !dbUser.isBlank()) {
            conn = DriverManager.getConnection(jdbcUrl, dbUser, dbPassword != null ? dbPassword : "");
        } else {
            conn = DriverManager.getConnection(jdbcUrl);
        }
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON;");
            st.execute("PRAGMA busy_timeout = 5000;");
        } catch (SQLException ignored) {
        }
        return conn;
    }

    public void initializeSchema() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("schema.sql")) {
            if (is == null) {
                throw new IllegalStateException("schema.sql classpath icinde bulunamadi!");
            }
            String sql = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines()
                    .filter(line -> !line.trim().startsWith("--"))
                    .collect(Collectors.joining("\n"));

            String[] statements = sql.split(";");
            try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
                for (String raw : statements) {
                    String trimmed = raw.trim();
                    if (!trimmed.isEmpty()) {
                        // Eski veritabaninda index olusturulmadan once kolonlarin mevcut oldugundan emin ol
                        if (trimmed.toUpperCase().startsWith("CREATE INDEX")) {
                            continue;
                        }
                        stmt.execute(trimmed);
                    }
                }
                migrateExistingTables(conn);
                for (String raw : statements) {
                    String trimmed = raw.trim();
                    if (trimmed.toUpperCase().startsWith("CREATE INDEX")) {
                        stmt.execute(trimmed);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Veritabani semasi olusturulamadi: " + e.getMessage(), e);
        }
    }

    private void migrateExistingTables(Connection conn) throws SQLException {
        Map<String, String> techCols = new LinkedHashMap<>();
        techCols.put("average_rating", "REAL NOT NULL DEFAULT 0.0");
        techCols.put("rating_count", "INTEGER NOT NULL DEFAULT 0");
        ensureColumns(conn, "technicians", techCols);

        Map<String, String> ticketCols = new LinkedHashMap<>();
        ticketCols.put("asset_code", "VARCHAR(40)");
        ticketCols.put("chronic_asset_bonus", "INTEGER DEFAULT 0");
        ticketCols.put("used_part_id", "INTEGER");
        ticketCols.put("used_part_name", "VARCHAR(150)");
        ticketCols.put("part_cost", "REAL DEFAULT 0.0");
        ticketCols.put("requires_approval", "INTEGER DEFAULT 0");
        ticketCols.put("approval_status", "VARCHAR(30) DEFAULT 'NONE'");
        ticketCols.put("sla_deadline", "VARCHAR(40)");
        ticketCols.put("sla_breached", "INTEGER DEFAULT 0");
        ticketCols.put("rating", "INTEGER");
        ticketCols.put("rating_comment", "TEXT");
        ensureColumns(conn, "tickets", ticketCols);
    }

    private void ensureColumns(Connection conn, String tableName, Map<String, String> expectedCols) throws SQLException {
        Set<String> existing = new HashSet<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(" + tableName + ")")) {
            while (rs.next()) {
                existing.add(rs.getString("name").toLowerCase());
            }
        } catch (SQLException ignored) {
            return;
        }

        try (Statement st = conn.createStatement()) {
            for (Map.Entry<String, String> entry : expectedCols.entrySet()) {
                if (!existing.contains(entry.getKey().toLowerCase())) {
                    st.execute("ALTER TABLE " + tableName + " ADD COLUMN " + entry.getKey() + " " + entry.getValue());
                }
            }
        }
    }
}
