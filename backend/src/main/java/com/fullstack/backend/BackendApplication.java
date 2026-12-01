package com.fullstack.backend;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Slf4j
@SpringBootApplication
@EnableJpaAuditing
@MapperScan("com.fullstack.backend.modules.**.mapper")
public class BackendApplication {

    private static final String STARTUP_BANNER = "\n\n\n   _________                  .__               _________ __                 __             .___\n" +
            " /   _____/ ______________  _|__| ____  ____  /   _____//  |______ ________/  |_  ____   __| _/\n" +
            " \\_____  \\_/ __ \\_  __ \\  \\/ /  |/ ___\\/ __ \\ \\_____  \\\\   __\\__  \\\\_  __ \\   __\\/ __ \\ / __ | \n" +
            " /        \\  ___/|  | \\/\\   /|  \\  \\__\\  ___/ /        \\|  |  / __ \\|  | \\/|  | \\  ___// /_/ | \n" +
            "/_______  /\\___  >__|    \\_/ |__|\\___  >___  >_______  /|__| (____  /__|   |__|  \\___  >____ | \n" +
            "        \\/     \\/                    \\/    \\/        \\/           \\/                 \\/     \\/ \n\n\n";

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
        log.info("{}",STARTUP_BANNER);

    }
}
