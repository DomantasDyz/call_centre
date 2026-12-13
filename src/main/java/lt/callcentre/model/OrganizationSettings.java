package lt.callcentre.model;

public class OrganizationSettings {
    private final int organizationId;
    private final String organizationName;
    private int maxActiveCallsPerOperator;

    public OrganizationSettings(int organizationId, String organizationName, int maxActiveCallsPerOperator) {
        this.organizationId = organizationId;
        this.organizationName = organizationName;
        this.maxActiveCallsPerOperator = maxActiveCallsPerOperator;
    }

    public int getOrganizationId() { return organizationId; }
    public String getOrganizationName() { return organizationName; }
    public int getMaxActiveCallsPerOperator() { return maxActiveCallsPerOperator; }
    public void setMaxActiveCallsPerOperator(int maxActiveCallsPerOperator) {
        this.maxActiveCallsPerOperator = maxActiveCallsPerOperator;
    }
}
