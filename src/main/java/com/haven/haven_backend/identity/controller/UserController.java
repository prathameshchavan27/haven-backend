package com.haven.haven_backend.identity.controller;

import com.haven.haven_backend.identity.dto.request.CompleteProfileRequest;
import com.haven.haven_backend.identity.dto.response.UserProfileResponse;
import com.haven.haven_backend.identity.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @PutMapping("/complete-profile")
    public ResponseEntity<UserProfileResponse> updateUser(@Valid @RequestBody CompleteProfileRequest request) {
        // Implement logic to update user
        UserProfileResponse profile = userService.completeProfile(request);

        return ResponseEntity.ok(profile);
    }

    @GetMapping("/profile")
    public ResponseEntity<UserProfileResponse> getUserProfile() {
        // Implement logic to retrieve user profile
        UserProfileResponse profile = userService.getUserProfile();

        return ResponseEntity.ok(profile);
    }
}
