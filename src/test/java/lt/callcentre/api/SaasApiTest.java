package lt.callcentre.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.database.path=build/test-data/saas-api.db")
@AutoConfigureMockMvc
class SaasApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void requestWithoutLoginIsRejected() throws Exception {
        mockMvc.perform(get("/api/calls"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void organizationOneUserCannotModifyOrganizationTwoCallByChangingId() throws Exception {
        mockMvc.perform(put("/api/calls/50/vip")
                        .header("Authorization", basic("domantas", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vip\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void operatorCanStillChangeVipLikeInStageTwo() throws Exception {
        mockMvc.perform(put("/api/calls/1/vip")
                        .header("Authorization", basic("jonas", "operator123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vip\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vip").value(true));
    }

    @Test
    void operatorRoleCannotChangeOrganizationLimit() throws Exception {
        mockMvc.perform(put("/api/settings")
                        .header("Authorization", basic("jonas", "operator123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxActiveCallsPerOperator\":2}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminChangesOnlyOwnOrganizationLimit() throws Exception {
        mockMvc.perform(put("/api/settings")
                        .header("Authorization", basic("domantas", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxActiveCallsPerOperator\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(1))
                .andExpect(jsonPath("$.maxActiveCallsPerOperator").value(2));

        mockMvc.perform(get("/api/settings")
                        .header("Authorization", basic("ernest", "admin123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(2))
                .andExpect(jsonPath("$.maxActiveCallsPerOperator").value(1));
    }

    private String basic(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
