package lt.callcentre.repository;

import lt.callcentre.model.Call;
import lt.callcentre.model.CallStatus;

import java.io.File;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SQLiteCallRepository implements CallRepository {
    private final String databaseUrl;

    public SQLiteCallRepository(String databaseFile) {
        File file = new File(databaseFile);
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }

        this.databaseUrl = "jdbc:sqlite:" + databaseFile;
        createTable();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(databaseUrl);
    }

    private void createTable() {
        String sql = """
                CREATE TABLE IF NOT EXISTS calls (
                    id INTEGER NOT NULL,
                    organization_id INTEGER NOT NULL,
                    operator_id TEXT NOT NULL,
                    phone_number TEXT NOT NULL,
                    vip INTEGER NOT NULL,
                    created_at TEXT NOT NULL,
                    status TEXT NOT NULL,
                    PRIMARY KEY (organization_id, operator_id, id)
                )
                """;

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko sukurti skambučių lentelės.", e);
        }
    }

    @Override
    public void save(Call call) {
        String sql = """
                INSERT INTO calls (id, organization_id, operator_id, phone_number, vip, created_at, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, call.getId());
            preparedStatement.setInt(2, call.getOrganizationId());
            preparedStatement.setString(3, call.getOperatorId());
            preparedStatement.setString(4, call.getPhoneNumber());
            preparedStatement.setInt(5, call.isVip() ? 1 : 0);
            preparedStatement.setString(6, call.getCreatedAt().toString());
            preparedStatement.setString(7, call.getStatus().name());
            preparedStatement.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko išsaugoti skambučio.", e);
        }
    }

    @Override
    public List<Call> getCallsForOperator(int organizationId, String operatorId) {
        List<Call> calls = new ArrayList<>();
        String sql = """
                SELECT * FROM calls
                WHERE organization_id = ? AND operator_id = ?
                ORDER BY id
                """;

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, organizationId);
            preparedStatement.setString(2, operatorId);

            try (ResultSet result = preparedStatement.executeQuery()) {
                while (result.next()) {
                    calls.add(readCall(result));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko nuskaityti skambučių.", e);
        }

        return calls;
    }

    @Override
    public Call findByIdForOperator(int organizationId, String operatorId, int callId) {
        String sql = """
                SELECT * FROM calls
                WHERE organization_id = ? AND operator_id = ? AND id = ?
                """;

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setInt(1, organizationId);
            preparedStatement.setString(2, operatorId);
            preparedStatement.setInt(3, callId);

            try (ResultSet result = preparedStatement.executeQuery()) {
                if (result.next()) {
                    return readCall(result);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko rasti skambučio.", e);
        }

        return null;
    }

    @Override
    public void update(Call call) {
        String sql = """
                UPDATE calls
                SET phone_number = ?, vip = ?, created_at = ?, status = ?
                WHERE organization_id = ? AND operator_id = ? AND id = ?
                """;

        try (Connection connection = connect();
             PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            preparedStatement.setString(1, call.getPhoneNumber());
            preparedStatement.setInt(2, call.isVip() ? 1 : 0);
            preparedStatement.setString(3, call.getCreatedAt().toString());
            preparedStatement.setString(4, call.getStatus().name());
            preparedStatement.setInt(5, call.getOrganizationId());
            preparedStatement.setString(6, call.getOperatorId());
            preparedStatement.setInt(7, call.getId());
            preparedStatement.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Nepavyko atnaujinti skambučio.", e);
        }
    }

    private Call readCall(ResultSet result) throws SQLException {
        Call call = new Call(
                result.getInt("id"),
                result.getInt("organization_id"),
                result.getString("operator_id"),
                result.getString("phone_number"),
                result.getInt("vip") == 1,
                LocalDateTime.parse(result.getString("created_at"))
        );

        call.setStatus(CallStatus.valueOf(result.getString("status")));
        return call;
    }
}
