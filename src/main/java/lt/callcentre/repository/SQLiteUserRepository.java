package lt.callcentre.repository;

import lt.callcentre.model.User;
import lt.callcentre.model.UserRole;

import java.io.File;
import java.sql.*;

public class SQLiteUserRepository implements UserRepository {
    private final String databaseUrl;

    public SQLiteUserRepository(String databaseFile) {
        File file = new File(databaseFile);
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }

        this.databaseUrl = "jdbc:sqlite:" + databaseFile;
        createTable();
        addSampleUsers();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(databaseUrl);
    }

    private void createTable() {
        String sql = """
                CREATE TABLE IF NOT EXISTS users (
                    username TEXT PRIMARY KEY,
                    password TEXT NOT NULL,
                    organization_id INTEGER NOT NULL,
                    operator_id TEXT NOT NULL,
                    role TEXT NOT NULL
                )
                """;

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko sukurti vartotojų lentelės.", e);
        }
    }

    private void addSampleUsers() {
        saveIfMissing(new User("domantas", "admin123", 1, "Domantas", UserRole.ADMIN));
        saveIfMissing(new User("jonas", "operator123", 1, "Jonas", UserRole.OPERATOR));
        saveIfMissing(new User("ernest", "admin123", 2, "Ernest", UserRole.ADMIN));
    }

    private void saveIfMissing(User user) {
        String sql = """
                INSERT OR IGNORE INTO users (username, password, organization_id, operator_id, role)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, user.getUsername());
            preparedStatement.setString(2, user.getPassword());
            preparedStatement.setInt(3, user.getOrganizationId());
            preparedStatement.setString(4, user.getOperatorId());
            preparedStatement.setString(5, user.getRole().name());
            preparedStatement.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko sukurti pavyzdinio vartotojo.", e);
        }
    }

    @Override
    public User findByUsername(String username) {
        String sql = "SELECT * FROM users WHERE username = ?";

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, username);

            try (ResultSet result = preparedStatement.executeQuery()) {
                if (result.next()) {
                    return new User(
                            result.getString("username"),
                            result.getString("password"),
                            result.getInt("organization_id"),
                            result.getString("operator_id"),
                            UserRole.valueOf(result.getString("role"))
                    );
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko rasti vartotojo.", e);
        }

        return null;
    }
}
