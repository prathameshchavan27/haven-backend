package com.haven.haven_backend.identity.service;


import com.haven.haven_backend.common.exceptions.EmailAlreadyRegisteredException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.identity.dto.request.CompleteProfileRequest;
import com.haven.haven_backend.identity.dto.request.SignUpDto;
import com.haven.haven_backend.identity.dto.UserDto;
import com.haven.haven_backend.identity.dto.response.UserProfileResponse;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.mapper.IdentityMapper;
import com.haven.haven_backend.identity.repository.UserRepository;
import com.haven.haven_backend.masterdata.entity.State;
import com.haven.haven_backend.masterdata.repository.StateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.security.authentication.BadCredentialsException;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class UserService implements UserDetailsService {

    private final UserRepository userRepository;
    private final ModelMapper modelMapper;
    private final PasswordEncoder passwordEncoder;
    private final StateRepository stateRepository;
    private final IdentityMapper identityMapper;
    private final AuthRateLimiter authRateLimiter;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new BadCredentialsException("User with email "+ username +" not found"));
    }

    public User getUserByExternalId(UUID userExternalId) {
        return userRepository.findByExternalId(userExternalId).orElseThrow(() -> new ResourceNotFoundException("USER","User with id "+ userExternalId +
                " not found"));
    }

    public User getUsrByEmail(String email) {
        return userRepository.findByEmail(email).orElse(null);
    }


    public UserDto signUp(SignUpDto signUpDto, String ipAddress) {
        authRateLimiter.checkSignup(ipAddress);
        Optional<User> user = userRepository.findByEmail(signUpDto.email());
        if(user.isPresent()) {
            throw new EmailAlreadyRegisteredException();
        }

        User toBeCreatedUser = User.builder()
                .email(signUpDto.email())
                .username(signUpDto.username())
                .passwordHash(passwordEncoder.encode(signUpDto.password()))
                .isProfileComplete(false)
                .build();

        User savedUser;
        try {
            // Flush so a concurrent signup that slipped past the check above fails here on the unique email constraint.
            savedUser = userRepository.saveAndFlush(toBeCreatedUser);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailAlreadyRegisteredException();
        }
        log.info("User signed up: userId={}", savedUser.getExternalId());
        return new UserDto(
                savedUser.getExternalId(),
                savedUser.getEmail(),
                savedUser.getUsername()
        );
    }

    public User save(User newUser) {
        return userRepository.save(newUser);
    }

    public UserProfileResponse completeProfile(CompleteProfileRequest request) {
        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userRepository.findByExternalId(u.getExternalId())
                .orElseThrow(() -> new ResourceNotFoundException("USER", "Profile context not found"));
        if (request.stateId() != null) {
            State preSeededState = stateRepository.findById(request.stateId())
                    .orElseThrow(() -> new ResourceNotFoundException("LOCATION", "Selected location region does not exist"));
            user.setState(preSeededState);
        }

        user.setHometown(request.hometown());
        user.setGender(request.gender());
        user.getTravelTags().clear();
        user.getTravelTags().addAll(request.travelTags());
        user.setIsProfileComplete(true);
        userRepository.save(user);
        log.info("Profile completed: userId={}, stateId={}, tags={}", user.getExternalId(), request.stateId(), request.travelTags());


        return new UserProfileResponse(
                user.getExternalId(),
                user.getUsername(),
                user.getGender(),
                user.getHometown(),
                user.getState() != null ? user.getState().getName() : null,
                user.getState() != null && user.getState().getCountry() != null ? user.getState().getCountry().getName() : null,
                user.getState() != null && user.getState().getCountry() != null ? user.getState().getCountry().getIsoCode() : null,
                user.getIsProfileComplete(),
                user.getTravelTags()
        );
    }

    public UserProfileResponse getUserProfile() {
        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userRepository.findProfileByExternalId(u.getExternalId())
                .orElseThrow(() -> new ResourceNotFoundException("USER", "Profile context not found"));
        return identityMapper.toUserProfileResponse(user);
    }
}






















