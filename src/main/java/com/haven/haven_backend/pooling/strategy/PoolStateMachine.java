package com.haven.haven_backend.pooling.strategy;

import com.haven.haven_backend.common.enums.PoolEvent;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.exceptions.InvalidStateTransitionException;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PoolStateMachine {

    private record Transition(
            PoolStatus from,
            PoolEvent event
    ) {}

    private static final Map<Transition, PoolStatus> TRANSITIONS =
            Map.ofEntries(
                    Map.entry(
                            new Transition(
                                    PoolStatus.OPEN,
                                    PoolEvent.POOL_BECAME_FULL
                            ),
                            PoolStatus.LOCKED
                    ),
                    Map.entry(
                            new Transition(
                                    PoolStatus.OPEN,
                                    PoolEvent.OWNER_LOCKED
                            ),
                            PoolStatus.LOCKED
                    ),
                    Map.entry(
                            new Transition(
                                    PoolStatus.LOCKED,
                                    PoolEvent.MEMBER_CANCELED
                            ),
                            PoolStatus.OPEN
                    ),
                    Map.entry(
                            new Transition(
                                    PoolStatus.OPEN,
                                    PoolEvent.OWNER_CANCELED
                            ),
                            PoolStatus.CANCELED
                    ),
                    Map.entry(
                            new Transition(
                                    PoolStatus.LOCKED,
                                    PoolEvent.OWNER_CANCELED
                            ),
                            PoolStatus.CANCELED
                    ),
                    Map.entry(
                            new Transition(
                                    PoolStatus.LOCKED,
                                    PoolEvent.OWNER_CONFIRMED_DEPARTURE
                            ),
                            PoolStatus.DEPARTED
                    )
            );

    public PoolStatus transition(
            PoolStatus currentStatus,
            PoolEvent event
    ) {
        PoolStatus nextStatus =
                TRANSITIONS.get(new Transition(currentStatus, event));

        if (nextStatus == null) {
            throw new InvalidStateTransitionException(
                    currentStatus.name(),
                    event.name()
            );
        }

        return nextStatus;
    }
}