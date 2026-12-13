package com.haven.haven_backend.masterdata.repository;

import com.haven.haven_backend.masterdata.entity.Country;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CountryRepository extends JpaRepository<Country, Integer> {
}
