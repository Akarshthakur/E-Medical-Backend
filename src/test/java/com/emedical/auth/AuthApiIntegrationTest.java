package com.emedical.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void patientCanRegisterAndLoginAndPublicDepartmentsAreAvailable() throws Exception {
        String email = "patient-" + System.nanoTime() + "@example.com";
        String registration = """
                {
                  "fullName": "Test Patient",
                  "email": "%s",
                  "password": "secure-pass",
                  "role": "PATIENT",
                  "dateOfBirth": "1990-01-01"
                }
                """.formatted(email);

        MvcResult registrationResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.fullName").value("Test Patient"))
                .andExpect(jsonPath("$.user.role").value("PATIENT"))
                .andReturn();

        JsonNode registered = objectMapper.readTree(registrationResult.getResponse().getContentAsString());
        String token = registered.path("token").asText();
        assertFalse(token.isBlank());
        assertFalse(registrationResult.getResponse().getContentAsString().contains("passwordHash"));

        String login = """
                {"email":"%s","password":"secure-pass"}
                """.formatted(email);
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("PATIENT"))
                .andReturn();
        assertNotNull(objectMapper.readTree(loginResult.getResponse().getContentAsString()).path("token"));

        mockMvc.perform(get("/api/v1/departments"))
                .andExpect(status().isOk());
    }

    @Test
    void protectedPathsRequireBearerTokenAndErrorsFollowApiShape() throws Exception {
        mockMvc.perform(get("/api/v1/protected-resource"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_NEEDED"))
                .andExpect(jsonPath("$.message").value("Log in first."))
                .andExpect(jsonPath("$.details").doesNotExist());
    }
}
