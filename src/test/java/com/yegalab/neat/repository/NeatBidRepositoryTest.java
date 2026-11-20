
package com.yegalab.neat.repository;

import com.yegalab.neat.model.NeatBid;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class NeatBidRepositoryTest {

    @Autowired
    private NeatBidRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @Transactional
    void 동일공고_UPSERT_검증() {

        // 1. 테스트 전용 공고번호 생성
        String bidNo = "TEST-" + UUID.randomUUID();
        UUID collectionId = UUID.randomUUID();

        NeatBid original = new NeatBid(
                bidNo,
                "최초 공고",
                "물품",
                "총액계약",
                "소액수의",
                "테스트학교",
                LocalDateTime.of(2026, 8, 7, 0, 0),
                "11:00",
                "낙찰",
                "복수",
                new BigDecimal("50617032"),
                "학교",
                LocalDate.of(2026, 8, 7),
                LocalDate.of(2026, 11, 19)
        );

        // 2. 최초 INSERT
        repository.upsertAll(
                List.of(original),
                collectionId,
                1
        );

        String countSql = """
                SELECT COUNT(*)
                FROM neat_bid
                WHERE etn_bid_no = ?
                """;

        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        countSql, Integer.class, bidNo
                )
        );

        // 최초 등록 시각 보관
        String firstSeenSql = """
                SELECT first_seen_at
                FROM neat_bid
                WHERE etn_bid_no = ?
                """;

        Timestamp firstSeen = jdbcTemplate.queryForObject(
                firstSeenSql,
                (rs, rowNum) -> rs.getTimestamp(1),
                bidNo
        );

        // 마지막 확인 시각을 과거로 변경하여 갱신 여부 검증
        jdbcTemplate.update("""
                UPDATE neat_bid
                SET last_seen_at = NOW() - INTERVAL '1 day'
                WHERE etn_bid_no = ?
                """, bidNo);

        // 3. 동일 공고번호로 변경 데이터 생성
        NeatBid updated = new NeatBid(
                bidNo,
                "수정된 공고",
                "물품",
                "총액계약",
                "소액수의",
                "테스트학교",
                LocalDateTime.of(2026, 8, 7, 0, 0),
                "11:00",
                "낙찰",
                "복수",
                new BigDecimal("51000000"),
                "학교",
                LocalDate.of(2026, 8, 7),
                LocalDate.of(2026, 11, 19)
        );

        // 4. 두 번째 UPSERT
        repository.upsertAll(
                List.of(updated),
                UUID.randomUUID(),
                2
        );

        // 5. 중복 행이 없는지 검증
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        countSql, Integer.class, bidNo
                )
        );

        // 6. 최신 공고명 검증
        String bidName = jdbcTemplate.queryForObject(
                "SELECT bid_nm FROM neat_bid WHERE etn_bid_no = ?",
                String.class,
                bidNo
        );

        assertEquals("수정된 공고", bidName);

        // 7. 금액 갱신 검증
        BigDecimal amount = jdbcTemplate.queryForObject(
                "SELECT etn_bid_plnprc FROM neat_bid WHERE etn_bid_no = ?",
                BigDecimal.class,
                bidNo
        );

        assertNotNull(amount);
        assertEquals(
                0,
                new BigDecimal("51000000").compareTo(amount)
        );

        // 8. 최초 등록 시각 유지 검증
        Timestamp firstSeenAfter = jdbcTemplate.queryForObject(
                firstSeenSql,
                (rs, rowNum) -> rs.getTimestamp(1),
                bidNo
        );

        assertEquals(firstSeen, firstSeenAfter);

        // 9. 마지막 확인 시각 갱신 검증
        Timestamp lastSeenAfter = jdbcTemplate.queryForObject(
                """
                SELECT last_seen_at
                FROM neat_bid
                WHERE etn_bid_no = ?
                """,
                (rs, rowNum) -> rs.getTimestamp(1),
                bidNo
        );

        assertNotNull(lastSeenAfter);
        assertTrue(lastSeenAfter.after(
                Timestamp.from(
                        java.time.Instant.now().minusSeconds(3600)
                )
        ));

        // 10. 수집 페이지 번호 갱신 검증
        Integer pageNo = jdbcTemplate.queryForObject(
                """
                SELECT last_requested_page_no
                FROM neat_bid
                WHERE etn_bid_no = ?
                """,
                Integer.class,
                bidNo
        );

        assertEquals(2, pageNo);

        System.out.println("===== UPSERT 테스트 성공 =====");
        System.out.println("공고번호: " + bidNo);
        System.out.println("최종 공고명: " + bidName);
        System.out.println("최종 금액: " + amount);
        System.out.println("최종 페이지: " + pageNo);
    }
}
