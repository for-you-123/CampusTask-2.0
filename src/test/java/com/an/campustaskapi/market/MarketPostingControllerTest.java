package com.an.campustaskapi.market;

import com.an.campustaskapi.task.AuthService;
import com.an.campustaskapi.task.InvalidTokenException;
import com.an.campustaskapi.task.SecurityConfig;
import com.an.campustaskapi.task.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MarketPostingController.class)
@Import(SecurityConfig.class)
class MarketPostingControllerTest {
    private static final Long USER_ID = 5L;
    private static final String TEST_TOKEN = "fake-market-token";
    private static final String AUTHORIZATION = "Bearer " + TEST_TOKEN;
    private final LocalDateTime deadline = LocalDateTime.now().plusDays(2).withNano(0);

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private MarketPostingService service;
    @MockBean
    private AuthService authService;

    private void authenticate() {
        when(authService.getUserFromToken(TEST_TOKEN))
                .thenReturn(new User(USER_ID, "student", "unused_hash"));
    }

    private String json(String title, String slots) {
        return """
                {"title":"%s","description":"Move equipment","totalSlots":%s,"deadline":"%s"}
                """.formatted(title, slots, deadline);
    }

    @Test
    void authenticatedPublisherGets201() throws Exception {
        authenticate();
        when(service.publish(any(CreatePostingRequest.class), eq(USER_ID)))
                .thenReturn(new MarketPostingResponse(9L, USER_ID, "Lab task", "Move equipment",
                        3, 3, PostingStatus.OPEN, deadline, LocalDateTime.now()));

        mockMvc.perform(post("/market/tasks")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON).content(json("Lab task", "3")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.publisherId").value(5))
                .andExpect(jsonPath("$.remainingSlots").value(3))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.publisher").doesNotExist());

        verify(service).publish(new CreatePostingRequest("Lab task", "Move equipment", 3, deadline), USER_ID);
    }

    @Test
    void unauthenticatedRequestGets401() throws Exception {
        mockMvc.perform(post("/market/tasks")
                        .contentType(MediaType.APPLICATION_JSON).content(json("Lab task", "3")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void invalidTokenGets401() throws Exception {
        when(authService.getUserFromToken(TEST_TOKEN)).thenThrow(new InvalidTokenException());
        mockMvc.perform(post("/market/tasks")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON).content(json("Lab task", "3")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void invalidSlotsGet400() throws Exception {
        authenticate();
        for (String slots : new String[]{"0", "101", "null"}) {
            mockMvc.perform(post("/market/tasks")
                            .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                            .contentType(MediaType.APPLICATION_JSON).content(json("Lab task", slots)))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void blankTitleGets400() throws Exception {
        authenticate();
        mockMvc.perform(post("/market/tasks")
                        .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON).content(json("", "3")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
