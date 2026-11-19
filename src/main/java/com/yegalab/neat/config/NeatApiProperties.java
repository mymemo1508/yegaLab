package com.yegalab.neat.config;

import java.net.URI;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "neat.api")
public record NeatApiProperties(
        @NotNull URI endpoint,
        @NotBlank String serviceKey,
        @NotBlank String useOrganNm,
        @Min(1) int numOfRows
) {
    @Override
    public String toString() {
        return "NeatApiProperties[serviceKey=숨김]";
    }
}