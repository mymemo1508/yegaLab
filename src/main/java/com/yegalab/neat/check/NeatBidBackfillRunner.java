
package com.yegalab.neat.check;

import com.yegalab.neat.model.NeatBid;
import com.yegalab.neat.parser.NeatXmlParser;
import com.yegalab.neat.repository.NeatBidRepository;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "neat.backfill.enabled",
        havingValue = "true"
)
public class NeatBidBackfillRunner implements ApplicationRunner {

    // 기존 원본 XML 수집 회차
    private static final UUID COLLECTION_ID = UUID.fromString(
            "dbb2c2f2-e5ee-4e49-9037-7b19e764d48e"
    );

    private final JdbcTemplate jdbcTemplate;
    private final NeatXmlParser parser;
    private final NeatBidRepository repository;

    public NeatBidBackfillRunner(
            JdbcTemplate jdbcTemplate,
            NeatXmlParser parser,
            NeatBidRepository repository
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.parser = parser;
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {

        // 1. 기존 XML 조회 (페이지별 최신 시도)
        String sql = """
                SELECT DISTINCT ON (requested_page_no)
                    requested_page_no,
                    raw_xml
                FROM neat_raw_page
                WHERE collection_id = ?
                  AND http_status = 200
                ORDER BY
                    requested_page_no,
                    attempt_no DESC,
                    stored_at DESC,
                    id DESC
                """;

        List<RawXmlPage> pages = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new RawXmlPage(
                        rs.getInt("requested_page_no"),
                        rs.getString("raw_xml")
                ),
                COLLECTION_ID
        );

        if (pages.isEmpty()) {
            throw new IllegalStateException(
                    "재적재할 원본 XML이 없습니다."
            );
        }

        int totalBids = 0;
        int expectedPageNo = 1;

        // 2. 원본 XML 페이지별 처리
        for (RawXmlPage page : pages) {

            if (page.pageNo() != expectedPageNo) {
                throw new IllegalStateException(
                        "원본 페이지 누락: " + expectedPageNo
                );
            }

            // 3. 기존 페이지 검증
            var parsed = parser.parse(page.rawXml());

            // DB에 저장된 요청 페이지 번호로 검증
            // API 응답 pageNo는 실제 요청 번호와 일치하지 않아 사용하지 않음
            if (page.pageNo() != expectedPageNo) {
                throw new IllegalStateException(
                        "원본 페이지 순서 불일치: " + page.pageNo()
                );
            }

            // 4. 신규 14개 필드 파싱
            List<NeatBid> bids =
                    parser.parseBids(page.rawXml());

            if (parsed.items().size() != bids.size()) {
                throw new IllegalStateException(
                        "파싱 건수 불일치: " + page.pageNo()
                );
            }

            // 5. 공고번호 일치 여부 확인
            for (int i = 0; i < bids.size(); i++) {
                if (!parsed.items().get(i).etnBidNo()
                        .equals(bids.get(i).etnBidNo())) {
                    throw new IllegalStateException(
                            "공고번호 불일치: " + page.pageNo()
                    );
                }
            }

            // 6. PostgreSQL UPSERT
            repository.upsertAll(
                    bids,
                    COLLECTION_ID,
                    page.pageNo()
            );

            totalBids += bids.size();
            expectedPageNo++;

            System.out.println(
                    "재적재 완료: " + page.pageNo()
                            + "/" + pages.size()
                            + "페이지, " + bids.size() + "건"
            );
        }

        System.out.println("===== NeaT 재적재 결과 =====");
        System.out.println("처리 페이지: " + pages.size());
        System.out.println("처리 공고: " + totalBids);
        System.out.println("===== 재적재 종료 =====");
    }

    private record RawXmlPage(
            int pageNo,
            String rawXml
    ) {
    }
}
