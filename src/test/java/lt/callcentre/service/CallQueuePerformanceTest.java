package lt.callcentre.service;

import lt.callcentre.model.Call;
import lt.callcentre.repository.InMemoryCallRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CallQueuePerformanceTest {

    @Test
    void ninetyFivePercentOfSelectionsAreFasterThan200Milliseconds() {
        long[] durations = new long[100];

        for (int run = 0; run < 100; run++) {
            InMemoryCallRepository repository = new InMemoryCallRepository();
            CallQueueService service = new CallQueueService(repository);

            for (int i = 1; i <= 1000; i++) {
                boolean vip = i % 10 == 0;
                service.addCall(new Call(
                        i,
                        1,
                        "PerformanceOperator",
                        "+37060000001",
                        vip,
                        LocalDateTime.now().minusSeconds(i)
                ));
            }

            long start = System.nanoTime();
            service.takeNextCall(1, "PerformanceOperator", 1);
            durations[run] = System.nanoTime() - start;
        }

        Arrays.sort(durations);
        double percentile95Milliseconds = durations[94] / 1_000_000.0;

        System.out.println("95 procentilis: " + percentile95Milliseconds + " ms");
        assertTrue(percentile95Milliseconds < 200,
                "95 % parinkimo operacijų turi būti greitesnės nei 200 ms");
    }
}
