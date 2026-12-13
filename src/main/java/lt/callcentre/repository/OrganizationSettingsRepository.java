package lt.callcentre.repository;

import lt.callcentre.model.OrganizationSettings;

public interface OrganizationSettingsRepository {
    OrganizationSettings findByOrganizationId(int organizationId);
    void update(OrganizationSettings settings);
}
