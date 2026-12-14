package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.identity.dto.request.LoginDto;
import com.haven.haven_backend.identity.dto.response.LoginResponseDto;
import com.haven.haven_backend.identity.entity.User;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserService userService;

    public LoginResponseDto login(LoginDto loginDto) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginDto.email(), loginDto.password())
        );

        User user = (User) authentication.getPrincipal();
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);
        return new LoginResponseDto(user.getExternalId(), accessToken, refreshToken);
    }

    public LoginResponseDto refreshToken(String refreshToken) {
       UUID userId = jwtService.getUserExternalIdFromRefreshToken(refreshToken);
       User user = userService.getUserByExternalId(userId);
       String accessToken = jwtService.generateAccessToken(user);
       return new LoginResponseDto(user.getExternalId(), accessToken, refreshToken);
    }

    public void logout(String refreshToken) {
        // 💡 Stateless architecture: No DB record to delete.
        // The token is invalidated by clearing the cookie from the browser.
        log.info("Stateless logout request processed successfully.");
    }
}