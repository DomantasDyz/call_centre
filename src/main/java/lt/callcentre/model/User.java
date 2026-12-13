package lt.callcentre.model;

public class User {
    private final String username;
    private final String password;
    private final int organizationId;
    private final String operatorId;
    private final UserRole role;

    public User(String username, String password, int organizationId, String operatorId, UserRole role) {
        this.username = username;
        this.password = password;
        this.organizationId = organizationId;
        this.operatorId = operatorId;
        this.role = role;
    }

    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public int getOrganizationId() { return organizationId; }
    public String getOperatorId() { return operatorId; }
    public UserRole getRole() { return role; }
}
