package lt.callcentre.repository;

import lt.callcentre.model.OrganizationSettings;

import java.io.File;
import java.sql.*;

public class SQLiteOrganizationSettingsRepository implements OrganizationSettingsRepository {
    private final String databaseUrl;

    public SQLiteOrganizationSettingsRepository(String databaseFile) {
        File file = new File(databaseFile);
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }

        this.databaseUrl = "jdbc:sqlite:" + databaseFile;
        createTable();
        addMaxActiveCallsColumnIfMissing();
        addSampleSettings();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(databaseUrl);
    }

    private void createTable() {
        String sql = """
                CREATE TABLE IF NOT EXISTS organization_settings (
                    organization_id INTEGER PRIMARY KEY,
                    organization_name TEXT NOT NULL,
                    max_active_calls_per_operator INTEGER NOT NULL DEFAULT 1
                )
                """;

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko sukurti organizacijų nustatymų lentelės.", e);
        }
    }

    // Leidžia paleisti naują III dalies versiją ir su jau anksčiau sukurta DB.
    private void addMaxActiveCallsColumnIfMissing() {
        boolean columnExists = false;

        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA table_info(organization_settings)")) {

            while (result.next()) {
                if ("max_active_calls_per_operator".equals(result.getString("name"))) {
                    columnExists = true;
                    break;
                }
            }

            if (!columnExists) {
                statement.execute("ALTER TABLE organization_settings " +
                        "ADD COLUMN max_active_calls_per_operator INTEGER NOT NULL DEFAULT 1");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko atnaujinti organizacijų nustatymų lentelės.", e);
        }
    }

    private void addSampleSettings() {
        saveIfMissing(new OrganizationSettings(1, "Vilnius Call Centre", 1));
        saveIfMissing(new OrganizationSettings(2, "Kaunas Call Centre", 1));
    }

    private void saveIfMissing(OrganizationSettings settings) {
        String sql = """
                INSERT OR IGNORE INTO organization_settings
                (organization_id, organization_name, max_active_calls_per_operator)
                VALUES (?, ?, ?)
                """;

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, settings.getOrganizationId());
            preparedStatement.setString(2, settings.getOrganizationName());
            preparedStatement.setInt(3, settings.getMaxActiveCallsPerOperator());
            preparedStatement.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko sukurti organizacijos nustatymų.", e);
        }
    }

    @Override
    public OrganizationSettings findByOrganizationId(int organizationId) {
        String sql = "SELECT * FROM organization_settings WHERE organization_id = ?";

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, organizationId);

            try (ResultSet result = preparedStatement.executeQuery()) {
                if (result.next()) {
                    return new OrganizationSettings(
                            result.getInt("organization_id"),
                            result.getString("organization_name"),
                            result.getInt("max_active_calls_per_operator")
                    );
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko rasti organizacijos nustatymų.", e);
        }

        return null;
    }

    @Override
    public void update(OrganizationSettings settings) {
        String sql = """
                UPDATE organization_settings
                SET max_active_calls_per_operator = ?
                WHERE organization_id = ?
                """;

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, settings.getMaxActiveCallsPerOperator());
            preparedStatement.setInt(2, settings.getOrganizationId());
            preparedStatement.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko atnaujinti organizacijos nustatymų.", e);
        }
    }
}
