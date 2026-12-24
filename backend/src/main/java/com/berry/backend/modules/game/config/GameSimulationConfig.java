package com.berry.backend.modules.game.config;

import com.berry.backend.common.infra.ws.WebSocketSessionManager;
import com.berry.backend.common.infra.ws.WsEnvelope;
import com.berry.backend.modules.game.service.GameConfigService;
import com.berry.backend.modules.game.service.GameSettlementService;
import com.berry.backend.modules.game.simulation.engine.GameSimulationEngine;
import com.berry.backend.modules.game.simulation.engine.RoomScheduler;
import com.berry.backend.modules.game.simulation.engine.SimulationSettings;
import com.berry.backend.modules.game.simulation.engine.WorkerShardRoomScheduler;
import com.berry.backend.modules.game.simulation.map.MapGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 游戏模拟层 Spring 装配：只负责创建引擎/调度器与出站投递适配，不向模拟核心注入 Spring Bean。
 */
@Configuration
public class GameSimulationConfig {

    @Bean
    public RoomScheduler roomScheduler(@Value("${game.simulation.worker-threads:0}") int workerThreads) {
        int workers = workerThreads > 0
                ? workerThreads
                : Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
        return new WorkerShardRoomScheduler(workers);
    }

    @Bean
    public SimulationSettings simulationSettings(
            @Value("${game.simulation.tick-rate:60}") int tickRate,
            @Value("${game.simulation.snapshot-every-ticks:3}") int snapshotEveryTicks,
            @Value("${game.simulation.command-queue-capacity:512}") int commandQueueCapacity) {
        return new SimulationSettings(tickRate, snapshotEveryTicks, commandQueueCapacity);
    }

    @Bean(destroyMethod = "shutdown")
    public GameSimulationEngine gameSimulationEngine(RoomScheduler roomScheduler,
                                                     SimulationSettings simulationSettings,
                                                     WebSocketSessionManager sessionManager,
                                                     GameSettlementService settlementService,
                                                     GameConfigService gameConfigService) {
        MapGenerator mapGenerator = new MapGenerator(
                gameConfigService.loadSnapshot().mapGenerationConfig());
        return new GameSimulationEngine(roomScheduler, simulationSettings,
                delivery -> sessionManager.sendToUserCode(delivery.userCode(),
                        new WsEnvelope(delivery.frame().type(), delivery.frame().data())),
                mapGenerator,
                settlementService::settle);
    }
}
