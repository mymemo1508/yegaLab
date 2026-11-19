package com.yegalab.neat.client;

import com.yegalab.neat.config.NeatApiProperties;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

@Component
public class NeatApiClient {

    private final NeatApiProperties properties;
    private final HttpClient httpClient;

    public NeatApiClient(NeatApiProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public String fetchPage(
            int pageNo,
            LocalDate startDate,
            LocalDate endDate,
            String bidName
    ) throws IOException, InterruptedException {

        RawResponse response = fetchRawPage(
                pageNo,
                startDate,
                endDate,
                bidName
        );

        if (response.httpStatus() != 200) {
            throw new IOException(
                    "NeaT API HTTP 오류: " + response.httpStatus()
            );
        }

        return response.rawXml();
    }

    public RawResponse fetchRawPage(
            int pageNo,
            LocalDate startDate,
            LocalDate endDate,
            String bidName
    ) throws IOException, InterruptedException {

        if (pageNo < 1) {
            throw new IllegalArgumentException(
                    "페이지 번호는 1 이상이어야 합니다."
            );
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "시작일은 종료일보다 늦을 수 없습니다."
            );
        }

        String serviceKey = UriUtils.decode(
                properties.serviceKey(),
                StandardCharsets.UTF_8
        );

        URI uri = UriComponentsBuilder.fromUri(properties.endpoint())
                .queryParam("serviceKey", "{serviceKey}")
                .queryParam("pageNo", pageNo)
                .queryParam("numOfRows", properties.numOfRows())
                .queryParam(
                        "bidOpentStsrDt",
                        startDate.format(DateTimeFormatter.BASIC_ISO_DATE)
                )
                .queryParam(
                        "bidOpentEndDt",
                        endDate.format(DateTimeFormatter.BASIC_ISO_DATE)
                )
                .queryParam("useOrganNm", "{useOrganNm}")
                .queryParam("bidNm", "{bidNm}")
                .encode()
                .buildAndExpand(Map.of(
                        "serviceKey", serviceKey,
                        "useOrganNm", properties.useOrganNm(),
                        "bidNm", bidName
                ))
                .toUri();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/xml")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        return new RawResponse(
                response.statusCode(),
                Instant.now(),
                response.body()
        );
    }

    public record RawResponse(
            int httpStatus,
            Instant receivedAt,
            String rawXml
    ) {
    }
}