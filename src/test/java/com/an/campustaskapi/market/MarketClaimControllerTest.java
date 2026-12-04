package com.an.campustaskapi.market;

import com.an.campustaskapi.task.AuthService;
import com.an.campustaskapi.task.SecurityConfig;
import com.an.campustaskapi.task.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import java.time.LocalDateTime;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MarketClaimController.class)
@Import(SecurityConfig.class)
class MarketClaimControllerTest {
    @Autowired MockMvc mvc;
    @MockBean MarketClaimService service;
    @MockBean AuthService authService;
    private static final String URL = "/market/tasks/9/claims";
    private static final String TOKEN = "test-claim-token";

    private void authenticate() {
        when(authService.getUserFromToken(TOKEN)).thenReturn(new User(5L, "student", "hash"));
    }

    @Test void claimUsesAuthenticatedIdentity() throws Exception {
        authenticate();
        when(service.claim(9L, 5L)).thenReturn(new MarketClaimResponse(11L, 9L, 5L,
                ClaimStatus.CLAIMED, LocalDateTime.now()));
        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.claimantId").value(5))
                .andExpect(jsonPath("$.status").value("CLAIMED"));
        verify(service).claim(9L, 5L);
    }

    @Test void unauthenticatedGets401() throws Exception {
        mvc.perform(post(URL)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void conflictGets409() throws Exception {
        authenticate();
        when(service.claim(9L, 5L)).thenThrow(new MarketClaimException(HttpStatus.CONFLICT, "已满"));
        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
    }

    @Test void ownPostingGets403() throws Exception {
        authenticate();
        when(service.claim(9L, 5L)).thenThrow(new MarketClaimException(HttpStatus.FORBIDDEN, "自己的任务"));
        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isForbidden());
    }
}
