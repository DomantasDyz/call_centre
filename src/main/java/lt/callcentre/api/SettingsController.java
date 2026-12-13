package lt.callcentre.api;

import lt.callcentre.auth.AuthService;
import lt.callcentre.model.OrganizationSettings;
import lt.callcentre.model.User;
import lt.callcentre.model.UserRole;
import lt.callcentre.repository.OrganizationSettingsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final AuthService authService;
    private final OrganizationSettingsRepository settingsRepository;

    public SettingsController(AuthService authService,
                              OrganizationSettingsRepository settingsRepository) {
        this.authService = authService;
        this.settingsRepository = settingsRepository;
    }

    @GetMapping
    public OrganizationSettings getSettings(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        User user = authService.authenticate(authorization);
        return getOrganizationSettings(user.getOrganizationId());
    }

    @PutMapping
    public OrganizationSettings updateSettings(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody UpdateSettingsRequest request) {
        User user = authService.authenticate(authorization);
        authService.requireRole(user, UserRole.ADMIN);

        if (request.maxActiveCallsPerOperator() < 1 || request.maxActiveCallsPerOperator() > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Aktyvių skambučių limitas turi būti nuo 1 iki 5.");
        }

        OrganizationSettings settings = getOrganizationSettings(user.getOrganizationId());
        settings.setMaxActiveCallsPerOperator(request.maxActiveCallsPerOperator());
        settingsRepository.update(settings);
        return settings;
    }

    private OrganizationSettings getOrganizationSettings(int organizationId) {
        OrganizationSettings settings = settingsRepository.findByOrganizationId(organizationId);
        if (settings == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Organizacijos nustatymai nerasti.");
        }
        return settings;
    }

    public record UpdateSettingsRequest(int maxActiveCallsPerOperator) {
    }
}
