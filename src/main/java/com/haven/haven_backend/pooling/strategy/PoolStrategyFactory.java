package com.haven.haven_backend.pooling.strategy;

import com.haven.haven_backend.common.enums.PoolType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class PoolStrategyFactory {
     private final Map<PoolType, PoolStrategy> strategies;

     public PoolStrategyFactory(List<PoolStrategy> strategyList) {
         this.strategies = strategyList.stream()
                 .collect(Collectors.toMap(
                         PoolStrategy::getType,
                         Function.identity()
                 ));
     }

     public PoolStrategy getStrategy(PoolType type) {
         PoolStrategy strategy = strategies.get(type);
         if (strategy == null) {
             throw new IllegalArgumentException("No strategy registered for pool type: " + type);
         }
         return strategy;
     }
}
