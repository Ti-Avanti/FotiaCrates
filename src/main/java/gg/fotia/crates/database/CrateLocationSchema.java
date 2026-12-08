package gg.fotia.crates.database;

import java.sql.Connection;
import java.sql.SQLException;

final class CrateLocationSchema {
    static void upgrade(Connection connection) throws SQLException {
        addColumn(connection, "ce_id", "TEXT");
        addColumn(connection, "ce_entity", "VARCHAR(36)");
    }

    private static void addColumn(Connection connection, String name, String type) throws SQLException {
        if (hasColumn(connection, name)) return;
        try (var statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE crate_locations ADD COLUMN " + name + " " + type);
        } catch (SQLException exception) {
            // 共享 MySQL 时，另一台服务器可能刚完成迁移。
            if (!hasColumn(connection, name)) throw exception;
        }
    }

    private static boolean hasColumn(Connection connection, String name) throws SQLException {
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT * FROM crate_locations WHERE 1=0")) {
            var columns = rows.getMetaData();
            for (int i = 1; i <= columns.getColumnCount(); i++) {
                if (name.equalsIgnoreCase(columns.getColumnName(i))) return true;
            }
            return false;
        }
    }
}
