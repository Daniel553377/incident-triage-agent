package com.unlimit.triage.orchestrator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

@SpringBootApplication
public class OrchestratorApplication {

    public static void main(String[] args) {
        int exitCode = SpringApplication.exit(
                new SpringApplicationBuilder(OrchestratorApplication.class)
                        .web(WebApplicationType.NONE)
                        .run(args));
        System.exit(exitCode);
    }
}
