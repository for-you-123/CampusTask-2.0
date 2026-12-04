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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import java.time.LocalDateTime;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MarketWorkflowController.class)
@Import(SecurityConfig.class)
class MarketWorkflowControllerTest {
    @Autowired MockMvc mvc;
    @MockBean MarketWorkflowService service;
    @MockBean AuthService authService;
    private static final String ROOT = "/market/tasks/9/claims";
    private static final String AUTH = "Bearer workflow-test-token";

    private void login() {
        when(authService.getUserFromToken("workflow-test-token"))
                .thenReturn(new User(5L, "student", "unused"));
    }

    @Test void submitUsesAuthenticatedIdentity() throws Exception {
        login();
        when(service.submit(9L, 11L, 5L, new SubmitClaimRequest("done")))
                .thenReturn(new MarketClaimDetails(11L, 9L, 5L, ClaimStatus.SUBMITTED,
                        LocalDateTime.now(), "done", LocalDateTime.now(), null, null));
        mvc.perform(post(ROOT + "/11/submit").header(HttpHeaders.AUTHORIZATION, AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"done\",\"userId\":99}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.claimantId").value(5))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        verify(service).submit(9L, 11L, 5L, new SubmitClaimRequest("done"));
    }

    @Test void emptySubmissionReturns400() throws Exception {
        login();
        mvc.perform(post(ROOT + "/11/submit").header(HttpHeaders.AUTHORIZATION, AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"  \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void missingReviewDecisionReturns400() throws Exception {
        login();
        mvc.perform(post(ROOT + "/11/review").header(HttpHeaders.AUTHORIZATION, AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test void unauthenticatedReadReturns401() throws Exception {
        mvc.perform(get(ROOT + "/mine")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void forbiddenReviewReturns403() throws Exception {
        login();
        when(service.review(9L, 11L, 5L, new ReviewClaimRequest(true, null)))
                .thenThrow(new MarketClaimException(HttpStatus.FORBIDDEN, "publisher only"));
        mvc.perform(post(ROOT + "/11/review").header(HttpHeaders.AUTHORIZATION, AUTH)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":true}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
    }
}
