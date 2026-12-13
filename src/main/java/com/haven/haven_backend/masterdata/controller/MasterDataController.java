package com.haven.haven_backend.masterdata.controller;

import com.haven.haven_backend.masterdata.dto.CountryResponse;
import com.haven.haven_backend.masterdata.dto.StateResponse;
import com.haven.haven_backend.masterdata.repository.CountryRepository;
import com.haven.haven_backend.masterdata.repository.StateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/v1/masterdata")
@RequiredArgsConstructor
public class MasterDataController {
    private final CountryRepository countryRepository;
    private final StateRepository stateRepository;

    @GetMapping("/countries")
    public ResponseEntity<List<CountryResponse>> getCountries() {
        // Implement logic to retrieve countries
        return ResponseEntity.ok(countryRepository.findAll().stream()
                .map(c -> new CountryResponse(c.getId(), c.getName(), c.getIsoCode()))
                .toList());
    }

    @GetMapping("/countries/{countryId}/states")
    public ResponseEntity<List<StateResponse>> getStatesByCountry(@PathVariable Integer countryId) {
        return ResponseEntity.ok(stateRepository.findByCountryId(countryId).stream()
                .map(s -> new StateResponse(s.getId(), s.getName(), s.getStateCode(), countryId))
                .toList());
    }
}
