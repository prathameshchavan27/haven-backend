package com.haven.haven_backend.identity.controller;

import com.haven.haven_backend.identity.dto.AuthTokens;
import com.haven.haven_backend.identity.dto.request.LoginDto;
import com.haven.haven_backend.identity.dto.response.LoginResponseDto;
import com.haven.haven_backend.identity.dto.request.SignUpDto;
import com.haven.haven_backend.identity.dto.UserDto;
import com.haven.haven_backend.identity.service.AuthService;
import com.haven.haven_backend.identity.service.JwtService;
import com.haven.haven_backend.identity.service.UserService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;


@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String REFRESH_COOKIE = "refreshToken";

    private final UserService userService;
    private final AuthService authService;


    @PostMapping("/signup")
    public ResponseEntity<UserDto> signUp(@Valid @RequestBody SignUpDto signUpDto, HttpServletRequest request) {
        UserDto userDto = userService.signUp(signUpDto, request.getRemoteAddr());
        return ResponseEntity.ok(userDto);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginDto loginDto, HttpServletRequest request,
                                                  HttpServletResponse response) {
        AuthTokens tokens = authService.login(loginDto, request.getRemoteAddr());
        return withRefreshCookie(tokens, request, response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponseDto> refresh(HttpServletRequest request, HttpServletResponse response) {
        String refreshToken = readRefreshCookie(request)
                .orElseThrow(() -> new AuthenticationServiceException("Refresh token not found inside the Cookies"));

        AuthTokens tokens = authService.refreshToken(refreshToken);
        return withRefreshCookie(tokens, request, response);
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpServletRequest request, HttpServletResponse response) {
        // Revoke the refresh token server-side so it can't be used again, even if a copy of the cookie survives.
        readRefreshCookie(request).ifPresent(authService::logout);

        // Clear the cookie from the browser; attributes must match the ones set on login.
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO, request).toString());

        return ResponseEntity.ok("Logged out successfully");
    }

    private ResponseEntity<LoginResponseDto> withRefreshCookie(AuthTokens tokens, HttpServletRequest request,
                                                               HttpServletResponse response) {
        ResponseCookie cookie = refreshCookie(tokens.refreshToken(), JwtService.REFRESH_TOKEN_TTL, request);
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok(new LoginResponseDto(tokens.externalId(), tokens.accessToken()));
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge, HttpServletRequest request) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                // Only sent to /refresh and /logout, not to every API call.
                .path(request.getContextPath() + "/v1/auth")
                .maxAge(maxAge)
                .build();
    }

    private Optional<String> readRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies() != null ? request.getCookies() : new Cookie[0];
        return Arrays.stream(cookies)
                .filter(cookie -> REFRESH_COOKIE.equals(cookie.getName()))
                .findFirst()
                .map(Cookie::getValue);
    }
}
