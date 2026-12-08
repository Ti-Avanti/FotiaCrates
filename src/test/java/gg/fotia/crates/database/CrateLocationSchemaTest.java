package gg.fotia.crates.database;

import org.junit.jupiter.api.Test;

import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;

class CrateLocationSchemaTest {
    @Test
    void upgradeKeepsVanillaBindingsAndCanRunAgain() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE crate_locations (crate_id TEXT)");
            sql.execute("INSERT INTO crate_locations VALUES ('old')");
            CrateLocationSchema.upgrade(connection);
            sql.execute("INSERT INTO crate_locations VALUES ('new','test:chair','bba44191-aafd-43e8-8707-37b9e85b91bb')");
            CrateLocationSchema.upgrade(connection);
            try (var rows = sql.executeQuery("SELECT * FROM crate_locations ORDER BY rowid")) {
                assertTrue(rows.next());
                assertEquals("old", rows.getString("crate_id"));
                assertNull(rows.getString("ce_id"));
                assertNull(rows.getString("ce_entity"));
                assertTrue(rows.next());
                assertEquals("test:chair", rows.getString("ce_id"));
                assertEquals("bba44191-aafd-43e8-8707-37b9e85b91bb", rows.getString("ce_entity"));
            }
        }
    }
}
