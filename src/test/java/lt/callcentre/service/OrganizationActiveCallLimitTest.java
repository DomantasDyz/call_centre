package lt.callcentre.service;

import lt.callcentre.model.Call;
import lt.callcentre.repository.InMemoryCallRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class OrganizationActiveCallLimitTest {

    @Test
    void legacyLimitOneStillBlocksSecondActiveCall() {
        InMemoryCallRepository repository = new InMemoryCallRepository();
        CallQueueService service = new CallQueueService(repository);

        service.addCall(new Call(1, 1, "Domantas", "+37060000001", false,
                LocalDateTime.now().minusMinutes(10)));
        service.addCall(new Call(2, 1, "Domantas", "+37060000002", true,
                LocalDateTime.now().minusMinutes(1)));

        service.takeNextCall(1, "Domantas", 1);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.takeNextCall(1, "Domantas", 1)
        );
        assertEquals("Šis operatorius pasiekė aktyvių skambučių limitą!", exception.getMessage());
    }

    @Test
    void organizationLimitTwoAllowsTwoActiveCalls() {
        InMemoryCallRepository repository = new InMemoryCallRepository();
        CallQueueService service = new CallQueueService(repository);

        service.addCall(new Call(1, 1, "Domantas", "+37060000001", false,
                LocalDateTime.now().minusMinutes(10)));
        service.addCall(new Call(2, 1, "Domantas", "+37060000002", true,
                LocalDateTime.now().minusMinutes(1)));
        service.addCall(new Call(3, 1, "Domantas", "+37060000003", false,
                LocalDateTime.now().minusMinutes(5)));

        Call first = service.takeNextCall(1, "Domantas", 2);
        Call second = service.takeNextCall(1, "Domantas", 2);

        assertEquals(2, first.getId()); // sena VIP taisyklė išlieka
        assertEquals(1, second.getId()); // po VIP parenkamas seniausias paprastas

        assertThrows(IllegalStateException.class,
                () -> service.takeNextCall(1, "Domantas", 2));
    }

    @Test
    void organizationsWithSameOperatorNameAreStillIsolated() {
        InMemoryCallRepository repository = new InMemoryCallRepository();
        CallQueueService service = new CallQueueService(repository);

        service.addCall(new Call(1, 1, "Operatorius", "+37060000001", false, LocalDateTime.now()));
        service.addCall(new Call(1, 2, "Operatorius", "+37060000002", false, LocalDateTime.now()));

        assertEquals("+37060000001", service.getCalls(1, "Operatorius").get(0).getPhoneNumber());
        assertEquals("+37060000002", service.getCalls(2, "Operatorius").get(0).getPhoneNumber());
    }
}
