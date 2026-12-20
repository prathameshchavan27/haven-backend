package com.haven.haven_backend.pooling.controller;

import com.haven.haven_backend.pooling.service.PoolMemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/pool-members")
public class PoolMemberController {
    private final PoolMemberService poolMemberService;

    @PatchMapping("/{poolMemberExternalId}/approve")
    public ResponseEntity<String> approvePoolMember(@PathVariable UUID poolMemberExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(poolMemberService.approvePoolMember(poolMemberExternalId));
    }

    @PatchMapping("/{poolMemberExternalId}/cancel")
    public ResponseEntity<String> cancelRequest(@PathVariable UUID poolMemberExternalId) {
        // Implement the cancel logic here
        return ResponseEntity.status(HttpStatus.OK).body(poolMemberService.cancelPoolMember(poolMemberExternalId));
    }

    @PatchMapping("/{poolMemberExternalId}/reject")
    public ResponseEntity<String> rejectRequest(@PathVariable UUID poolMemberExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(poolMemberService.rejectPoolMember(poolMemberExternalId));
    }
}
