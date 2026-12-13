package com.haven.haven_backend.identity.controller;

import com.haven.haven_backend.identity.dto.request.LoginDto;
import com.haven.haven_backend.identity.dto.response.LoginResponseDto;
import com.haven.haven_backend.identity.dto.request.SignUpDto;
import com.haven.haven_backend.identity.dto.UserDto;
import com.haven.haven_backend.identity.service.AuthService;
import com.haven.haven_backend.identity.service.UserService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;

import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;


@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final AuthService authService;



    @PostMapping("/signup")
    public ResponseEntity<UserDto> signUp(@RequestBody SignUpDto signUpDto) {
        UserDto userDto = userService.signUp(signUpDto);
        return ResponseEntity.ok(userDto);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(@RequestBody LoginDto loginDto, HttpServletRequest request,
                                                  HttpServletResponse response) {
        LoginResponseDto loginResponseDto = authService.login(loginDto);

        Cookie cookie = new Cookie("refreshToken", loginResponseDto.refreshToken());
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
        return ResponseEntity.ok(loginResponseDto);
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponseDto> refresh(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies() != null ? request.getCookies() : new Cookie[0];
        String refreshToken = Arrays.stream(cookies).
                filter(cookie -> "refreshToken".equals(cookie.getName()))
                .findFirst()
                .map(Cookie::getValue)
                .orElseThrow(() -> new AuthenticationServiceException("Refresh token not found inside the Cookies"));

        LoginResponseDto loginResponseDto = authService.refreshToken(refreshToken);
        return ResponseEntity.ok(loginResponseDto);
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpServletRequest request, HttpServletResponse response) {
        // 1. Look for the refresh token cookie and invalidate it in your Database/Redis
        if (request.getCookies() != null) {
            Arrays.stream(request.getCookies())
                    .filter(cookie -> "refreshToken".equals(cookie.getName()))
                    .findFirst()
                    .map(Cookie::getValue)
                    .ifPresent(authService::logout); // Deletes the token record from the DB
        }

        // 2. Clear the cookie from the browser by sending an expired duplicate
        Cookie cookie = new Cookie("refreshToken", null);
        cookie.setHttpOnly(true);
//        cookie.setSecure(true); // Ensures it's only sent over HTTPS in production
        cookie.setPath("/");    // Must match the exact path from your login endpoint
        cookie.setMaxAge(0);    // 💡 Tells the browser to delete this cookie immediately

        response.addCookie(cookie);

        return ResponseEntity.ok("Logged out successfully");
    }
}
