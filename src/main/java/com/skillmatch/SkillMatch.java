package com.skillmatch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@io.swagger.v3.oas.annotations.OpenAPIDefinition(
    security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearer"))
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearer",
    type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP,scheme="bearer",bearerFormat="JWT")
@EnableScheduling
@SpringBootApplication
public class SkillMatch {
    public static void main(String[] args) {
        SpringApplication.run(SkillMatch.class, args);
    }
}
