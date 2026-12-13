package com.haven.haven_backend.common.exceptions;

import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void notFoundUsesResourceNameInErrorCode() {
        UUID id = UUID.randomUUID();

        ResponseEntity<ErrorResponse> response =
                handler.handleNotFound(new ResourceNotFoundException("POOL", id));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().errorCode()).isEqualTo("POOL_NOT_FOUND");
        assertThat(response.getBody().errorDescription()).isEqualTo("POOL not found: " + id);
        assertThat(response.getBody().timestamp()).isNotNull();
    }

    @Test
    void authenticationFailureIs401() {
        ResponseEntity<ApiError> response =
                handler.handleAuthenticationException(new BadCredentialsException("bad"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().getError()).isEqualTo("bad");
    }

    @Test
    void jwtFailureIs401() {
        ResponseEntity<ApiError> response =
                handler.handleJwtException(new ExpiredJwtException(null, null, "expired"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void forbiddenOperationIs403() {
        ResponseEntity<ErrorResponse> response =
                handler.handleForbiddenOperation(new ForbiddenOperationException("no"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().errorCode()).isEqualTo("FORBIDDEN");
        assertThat(response.getBody().errorDescription()).isEqualTo("no");
    }

    @Test
    void accessDeniedIs403() {
        ResponseEntity<ErrorResponse> response =
                handler.handleForbiddenOperation(new AccessDeniedException("Access Denied"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().errorCode()).isEqualTo("FORBIDDEN");
    }

    @Test
    void illegalStateIs409() {
        ResponseEntity<ErrorResponse> response =
                handler.handleIllegalStateException(new IllegalStateException("already joined"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().errorCode()).isEqualTo("INVALID_OPERATION");
        assertThat(response.getBody().errorDescription()).isEqualTo("already joined");
    }

    @Test
    void invalidStateTransitionIs409() {
        ResponseEntity<ErrorResponse> response = handler.handleInvalidStateTransition(
                new InvalidStateTransitionException("OPEN", "MEMBER_CANCELED"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().errorCode()).isEqualTo("INVALID_STATE_TRANSITION");
    }

    @Test
    void illegalArgumentIs400() {
        ResponseEntity<ErrorResponse> response =
                handler.handleIllegalArgumentException(new IllegalArgumentException("bad input"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().errorCode()).isEqualTo("INVALID_REQUEST");
    }

    @Test
    void dataIntegrityViolationIs409WithoutLeakingDatabaseDetails() {
        ResponseEntity<ErrorResponse> response = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("duplicate key value violates unique constraint \"uk_pool_passenger\""));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().errorCode()).isEqualTo("DATA_CONFLICT");
        assertThat(response.getBody().errorDescription()).doesNotContain("uk_pool_passenger");
    }

    @Test
    void optimisticLockingIs409() {
        ResponseEntity<ErrorResponse> response = handler.handleOptimisticLocking(
                new ObjectOptimisticLockingFailureException(Object.class, 1L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().errorCode()).isEqualTo("CONCURRENT_UPDATE");
    }

    @Test
    void unexpectedExceptionIs500WithoutLeakingTheMessage() {
        ResponseEntity<ErrorResponse> response =
                handler.handleUnexpected(new NullPointerException("secret internals"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().errorCode()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().errorDescription()).doesNotContain("secret internals");
    }
}
