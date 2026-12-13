package lt.callcentre.config;

import lt.callcentre.auth.AuthService;
import lt.callcentre.model.Call;
import lt.callcentre.repository.*;
import lt.callcentre.service.CallQueueService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

@Configuration
public class ApplicationConfig {

    @Bean
    public CallRepository callRepository(@Value("${app.database.path}") String databasePath) {
        return new SQLiteCallRepository(databasePath);
    }

    @Bean
    public UserRepository userRepository(@Value("${app.database.path}") String databasePath) {
        return new SQLiteUserRepository(databasePath);
    }

    @Bean
    public OrganizationSettingsRepository organizationSettingsRepository(
            @Value("${app.database.path}") String databasePath) {
        return new SQLiteOrganizationSettingsRepository(databasePath);
    }

    @Bean
    public CallQueueService callQueueService(CallRepository callRepository) {
        return new CallQueueService(callRepository);
    }

    @Bean
    public AuthService authService(UserRepository userRepository) {
        return new AuthService(userRepository);
    }

    @Bean
    public org.springframework.boot.CommandLineRunner sampleData(CallRepository callRepository) {
        return args -> {
            if (callRepository.getCallsForOperator(1, "Domantas").isEmpty()) {
                callRepository.save(new Call(1, 1, "Domantas", "+37060000001", false,
                        LocalDateTime.now().minusMinutes(10)));
                callRepository.save(new Call(2, 1, "Domantas", "+37060000002", true,
                        LocalDateTime.now().minusMinutes(1)));
            }

            if (callRepository.getCallsForOperator(1, "Jonas").isEmpty()) {
                callRepository.save(new Call(1, 1, "Jonas", "+37060000003", false,
                        LocalDateTime.now().minusMinutes(4)));
            }

            if (callRepository.getCallsForOperator(2, "Ernest").isEmpty()) {
                callRepository.save(new Call(50, 2, "Ernest", "+37061111111", false,
                        LocalDateTime.now().minusMinutes(10)));
                callRepository.save(new Call(51, 2, "Ernest", "+37062222222", true,
                        LocalDateTime.now().minusMinutes(1)));
            }
        };
    }
}
