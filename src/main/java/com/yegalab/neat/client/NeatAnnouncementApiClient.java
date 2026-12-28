
package com.yegalab.neat.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Component
public class NeatAnnouncementApiClient {

    private static final String BASE_URL =
            "https://apis.data.go.kr/B552845/eaTPubServiceN3/eaTBidListN3";

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.BASIC_ISO_DATE;

    private final HttpClient httpClient;
    private final String serviceKey;

    public NeatAnnouncementApiClient(
            @Value("${NEAT_API_SERVICE_KEY}") String serviceKey
    ) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        // 인코딩된 인증키와 일반 인증키 모두 처리
        this.serviceKey = URLDecoder.decode(
                serviceKey.replace("+", "%2B"),
                StandardCharsets.UTF_8
        );
    }

    public String fetchPage(
            LocalDate startDate,
            LocalDate endDate,
            String schoolName,
            int pageNo,
            int pageSize
    ) throws IOException, InterruptedException {

        if (schoolName == null || schoolName.isBlank()) {
            throw new IllegalArgumentException(
                    "이용기관명은 필수입니다."
            );
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "시작일은 종료일보다 늦을 수 없습니다."
            );
        }

        if (pageNo < 1 || pageSize < 1) {
            throw new IllegalArgumentException(
                    "페이지 번호와 크기는 1 이상이어야 합니다."
            );
        }

        String query = String.join("&",
                "serviceKey=" + encode(serviceKey),
                "pageNo=" + pageNo,
                "numOfRows=" + pageSize,
                "ancmStsrDt=" + startDate.format(DATE_FORMAT),
                "ancmEndDt=" + endDate.format(DATE_FORMAT),
                "useOrganNm=" + encode(schoolName),
                "dmdOrganNm=" + encode(schoolName)
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "?" + query))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8
                )
        );

        if (response.statusCode() != 200) {
            throw new IOException(
                    "입찰공고 API HTTP 오류: "
                            + response.statusCode()
            );
        }

        // API 응답 XML의 resultCode는 다음 파싱 단계에서 검증
        return response.body();
    }

    private static String encode(String value) {
        return URLEncoder.encode(
                value,
                StandardCharsets.UTF_8
        );
    }
}
