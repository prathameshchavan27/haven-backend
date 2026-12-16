package com.haven.haven_backend.pooling.controller;

import com.haven.haven_backend.pooling.dto.request.HostelPatchRequest;
import com.haven.haven_backend.pooling.dto.request.HostelRequest;
import com.haven.haven_backend.pooling.dto.response.HostelResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.service.HostelService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/hostels")
public class HostelHubController {
    private final HostelService hostelService;

    @PostMapping
    public ResponseEntity<HostelResponse> createHostel(@Valid @RequestBody HostelRequest request) {
        // Implement the logic to create a hostel
        return ResponseEntity.status(HttpStatus.CREATED).body(hostelService.createHostel(request));
    }

    @GetMapping("/{externalId}")
    public ResponseEntity<HostelResponse> getHostel(@PathVariable UUID externalId) {
        // Implement the logic to retrieve a hostel by externalId
        return ResponseEntity.status(HttpStatus.OK).body(hostelService.getHostelByExternalId(externalId));
    }

    @GetMapping
    public ResponseEntity<Iterable<HostelResponse>> getAllHostels() {
        // Implement the logic to retrieve all hostels
        return ResponseEntity.status(HttpStatus.OK).body(hostelService.getAllHostels());
    }

    @PatchMapping("/{externalId}")
    public ResponseEntity<HostelResponse> updateHostel(@Valid @RequestBody HostelPatchRequest request, @PathVariable UUID externalId) {
        // Implement the logic to update a hostel
        return ResponseEntity.status(HttpStatus.OK).body(hostelService.updateHostel(externalId, request));
    }

    @GetMapping("/boards/{qrSlugKey}")
    public ResponseEntity<HostelResponse> getHostelByQrSlugKey(@PathVariable String qrSlugKey) {
        // Implement the logic to retrieve a hostel by qrSlugKey
        return ResponseEntity.status(HttpStatus.OK).body(hostelService.getHostelByQrSlugKey(qrSlugKey));
    }

    @GetMapping("/{externalId}/pools")
    public ResponseEntity<Iterable<PoolResponse>> getPoolsByHostel(@PathVariable UUID externalId) {
        // Implement the logic to retrieve pools by hostel externalId
        return ResponseEntity.status(HttpStatus.OK).body(hostelService.getPoolsForHostel(externalId));
    }
}
