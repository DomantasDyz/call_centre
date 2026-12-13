package lt.callcentre.api;

import lt.callcentre.auth.AuthService;
import lt.callcentre.model.*;
import lt.callcentre.repository.OrganizationSettingsRepository;
import lt.callcentre.service.CallQueueService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/calls")
public class CallController {
    private final AuthService authService;
    private final CallQueueService callQueueService;
    private final OrganizationSettingsRepository settingsRepository;

    public CallController(AuthService authService,
                          CallQueueService callQueueService,
                          OrganizationSettingsRepository settingsRepository) {
        this.authService = authService;
        this.callQueueService = callQueueService;
        this.settingsRepository = settingsRepository;
    }

    @GetMapping
    public List<Call> getCalls(@RequestHeader(value = "Authorization", required = false) String authorization) {
        User user = authService.authenticate(authorization);
        return callQueueService.getCalls(user.getOrganizationId(), user.getOperatorId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Call addCall(@RequestHeader(value = "Authorization", required = false) String authorization,
                        @RequestBody AddCallRequest request) {
        User user = authService.authenticate(authorization);
        validatePhoneNumber(request.phoneNumber());

        int nextId = 1;
        for (Call call : callQueueService.getCalls(user.getOrganizationId(), user.getOperatorId())) {
            if (call.getId() >= nextId) {
                nextId = call.getId() + 1;
            }
        }

        Call call = new Call(
                nextId,
                user.getOrganizationId(),
                user.getOperatorId(),
                request.phoneNumber(),
                request.vip(),
                LocalDateTime.now()
        );
        callQueueService.addCall(call);
        return call;
    }

    @PostMapping("/next")
    public Call takeNextCall(@RequestHeader(value = "Authorization", required = false) String authorization) {
        User user = authService.authenticate(authorization);
        OrganizationSettings settings = settingsRepository.findByOrganizationId(user.getOrganizationId());
        if (settings == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Nerasti organizacijos nustatymai.");
        }

        return callQueueService.takeNextCall(
                user.getOrganizationId(),
                user.getOperatorId(),
                settings.getMaxActiveCallsPerOperator()
        );
    }

    @PostMapping("/active/complete")
    public Call completeActiveCall(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        User user = authService.authenticate(authorization);
        return callQueueService.endActiveCall(user.getOrganizationId(), user.getOperatorId());
    }

    @PutMapping("/{callId}/vip")
    public Call setVip(@RequestHeader(value = "Authorization", required = false) String authorization,
                       @PathVariable int callId,
                       @RequestBody SetVipRequest request) {
        User user = authService.authenticate(authorization);
        callQueueService.setVip(
                user.getOrganizationId(),
                user.getOperatorId(),
                callId,
                request.vip()
        );

        for (Call call : callQueueService.getCalls(user.getOrganizationId(), user.getOperatorId())) {
            if (call.getId() == callId) {
                return call;
            }
        }
        throw new IllegalArgumentException("Skambutis nerastas.");
    }

    private void validatePhoneNumber(String phoneNumber) {
        if (phoneNumber == null
                || !phoneNumber.startsWith("+370")
                || phoneNumber.length() != 12) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Telefono numeris turi prasidėti +370 ir turėti 12 simbolių.");
        }
    }

    public record AddCallRequest(String phoneNumber, boolean vip) {
    }

    public record SetVipRequest(boolean vip) {
    }
}
