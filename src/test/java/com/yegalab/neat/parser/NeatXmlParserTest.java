
package com.yegalab.neat.parser;

import com.yegalab.neat.model.NeatBid;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class NeatXmlParserTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private NeatXmlParser parser;

    @Test
    void 실제_XML에서_공고_14개_필드를_추출한다()
            throws Exception {

        // 1. DB에서 최근 수집된 원본 XML 조회
        String sql = """
                SELECT raw_xml
                FROM neat_raw_page
                WHERE http_status = 200
                  AND raw_xml LIKE '%<etnBidNo>%'
                ORDER BY received_at DESC, id DESC
                LIMIT 1
                """;

        String rawXml;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            assertTrue(rs.next(), "테스트할 XML이 없습니다.");

            rawXml = rs.getString("raw_xml");
        }

        // 2. 기존 파서와 신규 파서 실행
        NeatXmlParser.ParsedPage page =
                parser.parse(rawXml);

        List<NeatBid> bids =
                parser.parseBids(rawXml);

        // 3. 공고 건수 검증
        assertFalse(bids.isEmpty(), "공고가 추출되지 않았습니다.");

        assertEquals(
                page.items().size(),
                bids.size(),
                "기존 파서와 신규 파서의 공고 건수가 다릅니다."
        );

        // 4. 기존 주요 필드와 비교
        for (int i = 0; i < bids.size(); i++) {
            NeatBid bid = bids.get(i);
            NeatXmlParser.BidItem old = page.items().get(i);

            assertEquals(old.etnBidNo(), bid.etnBidNo());
            assertEquals(old.bidNm(), bid.bidNm());
            assertEquals(old.dmdOrganNm(), bid.dmdOrganNm());
        }

        // 5. 첫 번째 공고의 14개 필드 출력
        System.out.println("===== 파싱 결과 =====");
        System.out.println("공고 건수: " + bids.size());
        System.out.println(bids.getFirst());
    }
}
