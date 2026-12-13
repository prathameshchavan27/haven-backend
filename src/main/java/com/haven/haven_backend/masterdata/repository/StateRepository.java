package com.haven.haven_backend.masterdata.repository;

import com.haven.haven_backend.masterdata.entity.State;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public interface StateRepository extends JpaRepository<State, Integer> {
    List<State> findByCountryId(Integer countryId);
}
