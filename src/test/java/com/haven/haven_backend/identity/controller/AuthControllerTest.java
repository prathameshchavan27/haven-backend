package com.haven.haven_backend.identity.controller;

import com.haven.haven_backend.common.exceptions.EmailAlreadyRegisteredException;
import com.haven.haven_backend.common.exceptions.GlobalExceptionHandler;
import com.haven.haven_backend.common.exceptions.RateLimitExceededException;
import com.haven.haven_backend.identity.dto.AuthTokens;
import com.haven.haven_backend.identity.dto.UserDto;
import com.haven.haven_backend.identity.dto.request.LoginDto;
import com.haven.haven_backend.identity.dto.request.SignUpDto;
import com.haven.haven_backend.identity.service.AuthService;
import com.haven.haven_backend.identity.service.UserService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Duration;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock private UserService userService;
    @Mock private AuthService authService;

    @InjectMocks
    private AuthController controller;

    private MockMvc mvc;
    private final UUID externalId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void signUpReturnsCreatedUser() throws Exception {
        when(userService.signUp(new SignUpDto("a@b.c", "password1", "alice"), "127.0.0.1"))
                .thenReturn(new UserDto(externalId, "a@b.c", "alice"));

        mvc.perform(post("/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.c\",\"password\":\"password1\",\"username\":\"alice\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.externalId").value(externalId.toString()))
                .andExpect(jsonPath("$.email").value("a@b.c"));
    }

    @Test
    void invalidSignUpIs400WithEveryFailingField() throws Exception {
        mvc.perform(post("/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"short\",\"username\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(3))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'email')]").exists())
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'password')]").exists())
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'username')]").exists());
        verifyNoInteractions(userService);
    }

    @Test
    void duplicateSignUpIs409WithoutEchoingTheEmail() throws Exception {
        when(userService.signUp(any(), any())).thenThrow(new EmailAlreadyRegisteredException());

        mvc.perform(post("/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.c\",\"password\":\"password1\",\"username\":\"alice\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("SIGNUP_CONFLICT"))
                .andExpect(content().string(not(containsString("a@b.c"))));
    }

    @Test
    void signUpOverRateLimitIs429WithRetryAfter() throws Exception {
        when(userService.signUp(any(), any())).thenThrow(new RateLimitExceededException(60));

        mvc.perform(post("/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.c\",\"password\":\"password1\",\"username\":\"alice\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.errorCode").value("TOO_MANY_REQUESTS"));
    }

    @Test
    void loginReturnsAccessTokenAndSetsHardenedRefreshCookie() throws Exception {
        when(authService.login(new LoginDto("a@b.c", "pw"), "127.0.0.1"))
                .thenReturn(new AuthTokens(externalId, "access", "refresh"));

        mvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.c\",\"password\":\"pw\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(cookie().value("refreshToken", "refresh"))
                .andExpect(cookie().httpOnly("refreshToken", true))
                .andExpect(cookie().secure("refreshToken", true))
                .andExpect(cookie().sameSite("refreshToken", "Strict"))
                .andExpect(cookie().path("refreshToken", "/v1/auth"))
                .andExpect(cookie().maxAge("refreshToken", (int) Duration.ofDays(30).toSeconds()));
    }

    @Test
    void loginWithBadCredentialsIs401() throws Exception {
        when(authService.login(any(), any())).thenThrow(new BadCredentialsException("Bad credentials"));

        mvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.c\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginOverRateLimitIs429WithRetryAfter() throws Exception {
        when(authService.login(any(), any())).thenThrow(new RateLimitExceededException(60));

        mvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.c\",\"password\":\"nope\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(cookie().doesNotExist("refreshToken"));
    }

    @Test
    void refreshUsesTokenFromCookieAndSetsRotatedCookie() throws Exception {
        when(authService.refreshToken("refresh"))
                .thenReturn(new AuthTokens(externalId, "new-access", "new-refresh"));

        mvc.perform(post("/v1/auth/refresh").cookie(new Cookie("refreshToken", "refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(cookie().value("refreshToken", "new-refresh"))
                .andExpect(cookie().path("refreshToken", "/v1/auth"));
    }

    @Test
    void refreshWithoutRefreshCookieIs401() throws Exception {
        mvc.perform(post("/v1/auth/refresh").cookie(new Cookie("other", "x")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(authService);
    }

    @Test
    void refreshWithNoCookiesAtAllIs401() throws Exception {
        mvc.perform(post("/v1/auth/refresh"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutClearsRefreshCookie() throws Exception {
        mvc.perform(post("/v1/auth/logout").cookie(new Cookie("refreshToken", "refresh")))
                .andExpect(status().isOk())
                .andExpect(content().string("Logged out successfully"))
                .andExpect(cookie().maxAge("refreshToken", 0))
                .andExpect(cookie().secure("refreshToken", true))
                .andExpect(cookie().sameSite("refreshToken", "Strict"))
                .andExpect(cookie().path("refreshToken", "/v1/auth"));
        verify(authService).logout("refresh");
    }

    @Test
    void logoutWithoutCookiesStillSucceeds() throws Exception {
        mvc.perform(post("/v1/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge("refreshToken", 0));
        verifyNoInteractions(authService);
    }
}
