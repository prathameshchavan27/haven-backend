package com.haven.haven_backend.pooling.strategy;

import com.haven.haven_backend.common.enums.PoolEvent;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.exceptions.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PoolStateMachineTest {

    private final PoolStateMachine stateMachine = new PoolStateMachine();

    @ParameterizedTest(name = "{0} + {1} -> {2}")
    @CsvSource({
            "OPEN,   POOL_BECAME_FULL,          LOCKED",
            "OPEN,   OWNER_LOCKED,              LOCKED",
            "LOCKED, MEMBER_CANCELED,           OPEN",
            "OPEN,   OWNER_CANCELED,            CANCELED",
            "LOCKED, OWNER_CANCELED,            CANCELED",
            "LOCKED, OWNER_CONFIRMED_DEPARTURE, DEPARTED"
    })
    void allowsDefinedTransitions(PoolStatus from, PoolEvent event, PoolStatus expected) {
        assertThat(stateMachine.transition(from, event)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} + {1} is rejected")
    @CsvSource({
            "OPEN,     MEMBER_CANCELED",
            "OPEN,     OWNER_CONFIRMED_DEPARTURE",
            "LOCKED,   POOL_BECAME_FULL",
            "LOCKED,   OWNER_LOCKED",
            "DEPARTED, OWNER_CANCELED",
            "CANCELED, OWNER_LOCKED",
            "CANCELED, MEMBER_CANCELED"
    })
    void rejectsUndefinedTransitions(PoolStatus from, PoolEvent event) {
        assertThatThrownBy(() -> stateMachine.transition(from, event))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void rejectionMessageNamesStatusAndEvent() {
        assertThatThrownBy(() -> stateMachine.transition(PoolStatus.OPEN, PoolEvent.MEMBER_CANCELED))
                .hasMessage("Invalid state transition from OPEN to MEMBER_CANCELED");
    }
}
