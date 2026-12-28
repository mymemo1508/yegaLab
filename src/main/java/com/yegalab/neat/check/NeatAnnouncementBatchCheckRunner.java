
package com.yegalab.neat.check;

import com.yegalab.neat.collect.NeatAnnouncementCollector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@ConditionalOnProperty(
        prefix = "neat.announcement.batch",
        name = "enabled",
        havingValue = "true"
)
public class NeatAnnouncementBatchCheckRunner
        implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(
                    NeatAnnouncementBatchCheckRunner.class
            );

    private final JdbcTemplate jdbcTemplate;
    private final NeatAnnouncementCollector collector;

    public NeatAnnouncementBatchCheckRunner(
            JdbcTemplate jdbcTemplate,
            NeatAnnouncementCollector collector
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.collector = collector;
    }

    private record Candidate(
            String etnBidNo,
            String schoolName,
            LocalDate openDate
    ) {}

    @Override
    public void run(ApplicationArguments args) throws Exception {

        // 아직 상세정보를 수집하지 않은 광주 후보 5건
        String sql = """
                SELECT
                    b.etn_bid_no,
                    b.dmd_organ_nm,
                    b.bid_open_dt::date AS open_date
                FROM neat_bid b
                JOIN neat_bid_final_region_view v
                    ON b.etn_bid_no = v.etn_bid_no
                LEFT JOIN neat_bid_announcement a
                    ON b.etn_bid_no = a.etn_bid_no
                WHERE v.final_region_status = 'GWANGJU_CANDIDATE'
                  AND a.etn_bid_no IS NULL
                  AND b.bid_open_dt IS NOT NULL
                  AND NULLIF(BTRIM(b.dmd_organ_nm), '') IS NOT NULL
                ORDER BY b.bid_open_dt DESC, b.etn_bid_no
                LIMIT 20                
                """;

        List<Candidate> candidates = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new Candidate(
                        rs.getString("etn_bid_no"),
                        rs.getString("dmd_organ_nm"),
                        rs.getDate("open_date").toLocalDate()
                )
        );

        log.info("[공고 일괄 테스트] 대상: {}건",
                candidates.size());


        int saved = 0;
        int notFound = 0;
        int failed = 0;
        int skipped = 0;
        int unknown = 0;

        for (Candidate candidate : candidates) {

            log.info(
                    "[공고 수집] 시작: {} / {}",
                    candidate.etnBidNo(),
                    candidate.schoolName()
            );

            try {
                var result = collector.collectOne(
                        candidate.etnBidNo(),
                        candidate.schoolName(),
                        candidate.openDate().minusDays(30),
                        candidate.openDate()
                );

                if (!result.found()) {
                    notFound++;
                } else {
                    saved += result.saved();
                    skipped += result.skipped();
                    unknown += result.unknown();
                }

                log.info(
                        "[공고 수집] {} / found={} / saved={} / pages={}",
                        candidate.etnBidNo(),
                        result.found(),
                        result.saved(),
                        result.searchedPages()
                );

            } catch (InterruptedException e) {

                // 스레드 중단 요청은 무시하지 않음
                Thread.currentThread().interrupt();

                throw new IllegalStateException(
                        "공고 수집 작업 중단: "
                                + candidate.etnBidNo(),
                        e
                );

            } catch (Exception e) {

                // 개별 공고 실패가 전체 배치를 중단하지 않도록 처리
                failed++;

                log.error(
                        "[공고 수집 실패] 공고번호={} / 오류유형={}",
                        candidate.etnBidNo(),
                        e.getClass().getSimpleName(),
                        e
                );
            }
        }

        log.info(
                "[공고 일괄 테스트 완료] 대상={}, 저장={}, "
                        + "미발견={}, 실패={}, 제외={}, 처리건수미확인={}",
                candidates.size(),
                saved,
                notFound,
                failed,
                skipped,
                unknown
        );
    }
}
