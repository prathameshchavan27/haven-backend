package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.common.enums.Gender;
import com.haven.haven_backend.common.enums.TravelTags;
import com.haven.haven_backend.common.exceptions.EmailAlreadyRegisteredException;
import com.haven.haven_backend.common.exceptions.RateLimitExceededException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.identity.dto.UserDto;
import com.haven.haven_backend.identity.dto.request.CompleteProfileRequest;
import com.haven.haven_backend.identity.dto.request.SignUpDto;
import com.haven.haven_backend.identity.dto.response.UserProfileResponse;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.mapper.IdentityMapper;
import com.haven.haven_backend.identity.repository.UserRepository;
import com.haven.haven_backend.masterdata.entity.Country;
import com.haven.haven_backend.masterdata.entity.State;
import com.haven.haven_backend.masterdata.repository.StateRepository;
import com.haven.haven_backend.support.TestSecurity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private ModelMapper modelMapper;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private StateRepository stateRepository;
    @Mock private IdentityMapper identityMapper;
    @Mock private AuthRateLimiter authRateLimiter;

    @InjectMocks
    private UserService userService;

    private final UUID externalId = UUID.randomUUID();
    private final User user = TestSecurity.user(1L, externalId);

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    @Test
    void loadUserByUsernameFindsByEmail() {
        when(userRepository.findByEmail("a@b.c")).thenReturn(Optional.of(user));

        assertThat(userService.loadUserByUsername("a@b.c")).isSameAs(user);
    }

    @Test
    void loadUserByUsernameRejectsUnknownEmailAsBadCredentials() {
        when(userRepository.findByEmail("x@b.c")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.loadUserByUsername("x@b.c"))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void getUserByExternalIdThrowsNotFoundForUnknownUser() {
        when(userRepository.findByExternalId(externalId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserByExternalId(externalId))
                .isInstanceOf(ResourceNotFoundException.class)
                .extracting("resourceName").isEqualTo("USER");
    }

    @Test
    void getUserByExternalIdReturnsUser() {
        when(userRepository.findByExternalId(externalId)).thenReturn(Optional.of(user));

        assertThat(userService.getUserByExternalId(externalId)).isSameAs(user);
    }

    @Test
    void getUsrByEmailReturnsNullForUnknownEmail() {
        when(userRepository.findByEmail("x@b.c")).thenReturn(Optional.empty());

        assertThat(userService.getUsrByEmail("x@b.c")).isNull();
    }

    @Test
    void saveDelegatesToRepository() {
        when(userRepository.save(user)).thenReturn(user);

        assertThat(userService.save(user)).isSameAs(user);
    }

    @Nested
    class SignUp {

        @Test
        void createsUserWithHashedPasswordAndIncompleteProfile() {
            when(userRepository.findByEmail("new@b.c")).thenReturn(Optional.empty());
            when(passwordEncoder.encode("secret")).thenReturn("hashed");
            when(userRepository.saveAndFlush(any())).thenAnswer(inv -> {
                User saved = inv.getArgument(0);
                saved.setExternalId(externalId);
                return saved;
            });

            UserDto dto = userService.signUp(new SignUpDto("new@b.c", "secret", "newbie"), "10.0.0.1");

            verify(authRateLimiter).checkSignup("10.0.0.1");
            ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
            verify(userRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed");
            assertThat(saved.getValue().getIsProfileComplete()).isFalse();
            assertThat(dto).isEqualTo(new UserDto(externalId, "new@b.c", "newbie"));
        }

        @Test
        void rejectsDuplicateEmailWithGenericMessage() {
            when(userRepository.findByEmail("a@b.c")).thenReturn(Optional.of(user));

            assertThatThrownBy(() -> userService.signUp(new SignUpDto("a@b.c", "password1", "dup"), "10.0.0.1"))
                    .isInstanceOf(EmailAlreadyRegisteredException.class)
                    .message().doesNotContain("a@b.c");
            verify(userRepository, never()).saveAndFlush(any());
        }

        @Test
        void concurrentDuplicateCaughtByUniqueConstraintIsSameConflict() {
            when(userRepository.findByEmail("a@b.c")).thenReturn(Optional.empty());
            when(passwordEncoder.encode("password1")).thenReturn("hashed");
            when(userRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_users_email"));

            assertThatThrownBy(() -> userService.signUp(new SignUpDto("a@b.c", "password1", "dup"), "10.0.0.1"))
                    .isInstanceOf(EmailAlreadyRegisteredException.class);
        }

        @Test
        void rateLimitedSignUpNeverTouchesTheDatabase() {
            doThrow(new RateLimitExceededException(60)).when(authRateLimiter).checkSignup("10.0.0.1");

            assertThatThrownBy(() -> userService.signUp(new SignUpDto("a@b.c", "password1", "x"), "10.0.0.1"))
                    .isInstanceOf(RateLimitExceededException.class);
            verifyNoInteractions(userRepository, passwordEncoder);
        }
    }

    @Nested
    class CompleteProfile {

        @Test
        void setsStateHometownAndReplacesTravelTags() {
            TestSecurity.authenticateAs(user);
            User stored = TestSecurity.user(1L, externalId);
            stored.setTravelTags(new ArrayList<>(List.of(TravelTags.FOODIE)));
            Country india = Country.builder().id(1).name("India").isoCode("IND").build();
            State goa = State.builder().id(7).name("Goa").country(india).build();
            when(userRepository.findByExternalId(externalId)).thenReturn(Optional.of(stored));
            when(stateRepository.findById(7)).thenReturn(Optional.of(goa));

            UserProfileResponse response = userService.completeProfile(new CompleteProfileRequest(
                    "Panaji", 7, List.of(TravelTags.TREKKER, TravelTags.BACKPACKER), Gender.FEMALE));

            verify(userRepository).save(stored);
            assertThat(stored.getIsProfileComplete()).isTrue();
            assertThat(stored.getTravelTags()).containsExactly(TravelTags.TREKKER, TravelTags.BACKPACKER);
            assertThat(stored.getGender()).isEqualTo(Gender.FEMALE);
            assertThat(response.gender()).isEqualTo(Gender.FEMALE);
            assertThat(response.hometown()).isEqualTo("Panaji");
            assertThat(response.stateName()).isEqualTo("Goa");
            assertThat(response.countryName()).isEqualTo("India");
            assertThat(response.countryIso()).isEqualTo("IND");
            assertThat(response.isProfileComplete()).isTrue();
        }

        @Test
        void withoutStateLeavesLocationEmpty() {
            TestSecurity.authenticateAs(user);
            User stored = TestSecurity.user(1L, externalId);
            when(userRepository.findByExternalId(externalId)).thenReturn(Optional.of(stored));

            UserProfileResponse response = userService.completeProfile(
                    new CompleteProfileRequest("Pune", null, List.of(), null));

            assertThat(response.gender()).isNull();
            assertThat(response.stateName()).isNull();
            assertThat(response.countryName()).isNull();
            assertThat(response.countryIso()).isNull();
        }

        @Test
        void unknownStateIsNotFound() {
            TestSecurity.authenticateAs(user);
            when(userRepository.findByExternalId(externalId)).thenReturn(Optional.of(TestSecurity.user(1L, externalId)));
            when(stateRepository.findById(99)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.completeProfile(new CompleteProfileRequest("x", 99, List.of(), null)))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("LOCATION");
            verify(userRepository, never()).save(any());
        }
    }

    @Test
    void getUserProfileMapsCurrentUsersProfile() {
        TestSecurity.authenticateAs(user);
        UserProfileResponse mapped = new UserProfileResponse(externalId, "u", null, null, null, null, null, false, List.of());
        when(userRepository.findProfileByExternalId(externalId)).thenReturn(Optional.of(user));
        when(identityMapper.toUserProfileResponse(user)).thenReturn(mapped);

        assertThat(userService.getUserProfile()).isSameAs(mapped);
    }

    @Test
    void getUserProfileForMissingUserIsNotFound() {
        TestSecurity.authenticateAs(user);
        when(userRepository.findProfileByExternalId(externalId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserProfile())
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
