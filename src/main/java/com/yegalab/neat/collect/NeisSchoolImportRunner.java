
package com.yegalab.neis.collect;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(
        name = "neis.import.enabled",
        havingValue = "true"
)
public class NeisSchoolImportRunner implements ApplicationRunner {

    private static final int PAGE_SIZE = 100;

    private static final String UPSERT_SQL = """
            INSERT INTO neis_school (
                sd_schul_code,
                atpt_ofcdc_sc_code,
                atpt_ofcdc_sc_nm,
                schul_nm,
                schul_knd_sc_nm,
                lctn_sc_nm,
                org_rdnma,
                load_dtm
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (sd_schul_code)
            DO UPDATE SET
                atpt_ofcdc_sc_code = EXCLUDED.atpt_ofcdc_sc_code,
                atpt_ofcdc_sc_nm = EXCLUDED.atpt_ofcdc_sc_nm,
                schul_nm = EXCLUDED.schul_nm,
                schul_knd_sc_nm = EXCLUDED.schul_knd_sc_nm,
                lctn_sc_nm = EXCLUDED.lctn_sc_nm,
                org_rdnma = EXCLUDED.org_rdnma,
                load_dtm = EXCLUDED.load_dtm,
                updated_at = NOW()
            """;

    private final JdbcTemplate jdbcTemplate;
    private final JsonMapper jsonMapper;
    private final HttpClient httpClient;

    private final String apiKey;
    private final String targetRegionCode;

    public NeisSchoolImportRunner(
            JdbcTemplate jdbcTemplate,
            JsonMapper jsonMapper,
            @Value("${NEIS_API_KEY:}") String apiKey,
            @Value("${neis.import.region-code:F10}") String targetRegionCode
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonMapper = jsonMapper;
        this.apiKey = apiKey;
        this.targetRegionCode = targetRegionCode;

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "NEIS_API_KEY 환경변수가 필요합니다."
            );
        }

        int totalCount = -1;
        int processedCount = 0; // [추가] API에서 읽은 전체 행 수
        int savedCount = 0;
        int skippedCount = 0;   // [추가] 학교코드 누락 행 수
        int pageNo = 1;

        System.out.println("===== NEIS 학교정보 수집 시작 =====");

        while (true) {

            // 1. API 요청 URL 생성
            URI uri = UriComponentsBuilder
                    .fromUriString(
                            "https://open.neis.go.kr/hub/schoolInfo"
                    )
                    .queryParam("KEY", apiKey)
                    .queryParam("Type", "json")
                    .queryParam("pIndex", pageNo)
                    .queryParam("pSize", PAGE_SIZE)
                    .queryParam(
                            "ATPT_OFCDC_SC_CODE",
                            targetRegionCode
                    )
                    .build()
                    .encode()
                    .toUri();

            // 2. HTTP GET 요청
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "NEIS HTTP 오류: " + response.statusCode()
                );
            }

            // 3. JSON 파싱
            JsonNode root = jsonMapper.readTree(response.body());
            JsonNode schoolInfo = root.path("schoolInfo");

            if (!schoolInfo.isArray() || schoolInfo.size() < 2) {
                throw new IllegalStateException(
                        "NEIS API 응답 오류: "
                                + root.path("RESULT").toString()
                );
            }

            JsonNode head = schoolInfo.get(0).path("head");
            JsonNode rows = schoolInfo.get(1).path("row");

            if (!head.isArray() || head.isEmpty()
                    || !rows.isArray()) {
                throw new IllegalStateException(
                        "학교정보 응답 구조가 올바르지 않습니다."
                );
            }

            int responseTotal = head.get(0)
                    .path("list_total_count")
                    .asInt(-1);

            if (responseTotal < 1) {
                throw new IllegalStateException(
                        "학교 전체 건수가 올바르지 않습니다."
                );
            }

            if (totalCount == -1) {
                totalCount = responseTotal;
            } else if (totalCount != responseTotal) {
                throw new IllegalStateException(
                        "수집 중 학교 전체 건수가 변경되었습니다."
                );
            }

            int expectedSize = Math.min(
                    PAGE_SIZE,
                    totalCount - processedCount
            );

            if (rows.size() != expectedSize) {
                throw new IllegalStateException(
                        "페이지별 학교 건수 불일치: " + pageNo
                );
            }

            // 4. 학교 데이터 변환
            List<School> schools = new ArrayList<>();

            for (JsonNode row : rows) {

                // [추가] 학교코드 누락 행 제외
                String schoolCode = text(row, "SD_SCHUL_CODE");

                if (schoolCode == null) {
                    skippedCount++;

                    System.err.println(
                            "NEIS 학교코드 누락으로 제외: "
                                    + "페이지=" + pageNo
                                    + ", 학교명=" + text(row, "SCHUL_NM")
                    );

                    continue;
                }

                // 기존 지역코드 검증
                String regionCode = required(
                        row, "ATPT_OFCDC_SC_CODE"
                );

                if (!targetRegionCode.equals(regionCode)) {
                    throw new IllegalStateException(
                            "다른 교육청의 학교가 포함되었습니다."
                    );
                }

                // 정상 데이터만 저장 목록에 추가
                schools.add(new School(
                        schoolCode,
                        regionCode,
                        text(row, "ATPT_OFCDC_SC_NM"),
                        required(row, "SCHUL_NM"),
                        text(row, "SCHUL_KND_SC_NM"),
                        text(row, "LCTN_SC_NM"),
                        text(row, "ORG_RDNMA"),
                        text(row, "LOAD_DTM")
                ));
            }

            // 5. PostgreSQL UPSERT
            jdbcTemplate.batchUpdate(
                    UPSERT_SQL,
                    schools,
                    PAGE_SIZE,
                    (ps, school) -> {
                        ps.setString(1, school.code());
                        ps.setString(2, school.regionCode());
                        ps.setString(3, school.regionName());
                        ps.setString(4, school.name());
                        ps.setString(5, school.kind());
                        ps.setString(6, school.location());
                        ps.setString(7, school.address());
                        ps.setString(8, school.loadDate());
                    }
            );

            processedCount += rows.size();
            savedCount += schools.size();

            System.out.println(
                    "NEIS 학교 저장: "
                            + pageNo + "페이지, "
                            + schools.size() + "건"
            );

            if (processedCount >= totalCount) {
                break;
            }

            pageNo++;
        }

        System.out.println("===== NEIS 수집 완료 =====");
        System.out.println("전체 학교: " + totalCount);
        System.out.println("처리 건수: " + processedCount);
        System.out.println("저장 건수: " + savedCount);
        System.out.println("학교코드 누락 제외: " + skippedCount);
    }

    private String text(JsonNode node, String field) {
        String value = node.path(field).asText("").trim();
        return value.isEmpty() ? null : value;
    }

    private String required(JsonNode node, String field) {
        String value = text(node, field);

        if (value == null) {
            throw new IllegalArgumentException(
                    "NEIS 필수 항목 누락: " + field
            );
        }

        return value;
    }

    private record School(
            String code,
            String regionCode,
            String regionName,
            String name,
            String kind,
            String location,
            String address,
            String loadDate
    ) {
    }
}
