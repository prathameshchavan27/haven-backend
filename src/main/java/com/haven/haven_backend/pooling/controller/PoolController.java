package com.haven.haven_backend.pooling.controller;

import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.JoinPoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.JoinPoolResponse;
import com.haven.haven_backend.pooling.dto.response.PoolMemberResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.entity.PoolMember;
import com.haven.haven_backend.pooling.service.PoolService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/pools")
@RequiredArgsConstructor
public class PoolController {
    private final PoolService poolService;

    @PostMapping
    public ResponseEntity<PoolResponse> createPool(@Valid @RequestBody CreatePoolRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(poolService.createPool(request));
    }

    @GetMapping("/{poolExternalId}")
    public ResponseEntity<PoolResponse> getPool(@PathVariable UUID poolExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(poolService.getPool(poolExternalId));
    }

    @PatchMapping("/{poolExternalId}")
    public ResponseEntity<PoolResponse> updatePool(@PathVariable UUID poolExternalId, @Valid @RequestBody UpdatePoolRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(poolService.updatePool(poolExternalId, request));
    }

    @PostMapping("/{poolExternalId}/join")
    public ResponseEntity<JoinPoolResponse> joinPool(@PathVariable UUID poolExternalId, @Valid @RequestBody JoinPoolRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(poolService.joinPool(poolExternalId, request.requestedSeats()));
    }

    @GetMapping
    public ResponseEntity<Page<PoolResponse>> getPools(
            @PageableDefault(size = 10) Pageable pageable,
            @RequestParam(required = false) PoolType type,
            @RequestParam(required = false) PoolStatus status
    ) {
        return ResponseEntity.ok(
                poolService.getPools(
                        pageable,
                        type,
                        status
                )
        );
    }

    @PostMapping("/{poolExternalId}/lock")
    public ResponseEntity<String> lockPool(@PathVariable UUID poolExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(poolService.lock(poolExternalId));
    }

    @PostMapping("/{poolExternalId}/depart")
    public ResponseEntity<String> departPool(@PathVariable UUID poolExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(poolService.depart(poolExternalId));
    }

    @PostMapping("/{poolExternalId}/cancel")
    public ResponseEntity<String> cancelPool(@PathVariable UUID poolExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(poolService.cancel(poolExternalId));
    }

    @GetMapping("/{poolExternalId}/members")
    public ResponseEntity<List<PoolMemberResponse>> getPoolMembers(@PathVariable UUID poolExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(poolService.getPoolMembers(poolExternalId));
    }

    @GetMapping("/{poolExternalId}/members/me")
    public ResponseEntity<PoolMemberResponse> getMyMembership(@PathVariable UUID poolExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(poolService.getMyMembership(poolExternalId));
    }
}
