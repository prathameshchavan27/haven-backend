package com.haven.haven_backend.pooling.strategy;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.pooling.strategy.impl.ActivityPoolStrategy;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PoolStrategyFactoryTest {

    // Only getType() is used here, so the dependencies can be null
    private static ActivityPoolStrategy activityStrategy() {
        return new ActivityPoolStrategy(null, null, null);
    }

    @Test
    void returnsStrategyRegisteredForType() {
        ActivityPoolStrategy activity = activityStrategy();
        PoolStrategy transport = mock(PoolStrategy.class);
        when(transport.getType()).thenReturn(PoolType.TRANSPORT);

        PoolStrategyFactory factory = new PoolStrategyFactory(List.of(activity, transport));

        assertThat(factory.getStrategy(PoolType.ACTIVITY)).isSameAs(activity);
        assertThat(factory.getStrategy(PoolType.TRANSPORT)).isSameAs(transport);
    }

    @Test
    void throwsForUnregisteredType() {
        PoolStrategyFactory factory = new PoolStrategyFactory(List.of(activityStrategy()));

        assertThatThrownBy(() -> factory.getStrategy(PoolType.TRANSPORT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("TRANSPORT");
    }

    @Test
    void failsFastWhenTwoStrategiesClaimTheSameType() {
        assertThatThrownBy(() -> new PoolStrategyFactory(
                List.of(activityStrategy(), activityStrategy())))
                .isInstanceOf(IllegalStateException.class);
    }
}
