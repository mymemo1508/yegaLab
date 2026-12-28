
package com.yegalab.neat.repository;

import com.yegalab.neat.parser.NeatAnnouncementXmlParser.Announcement;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

@Repository
public class NeatAnnouncementRepository {

    private final JdbcTemplate jdbcTemplate;

    public NeatAnnouncementRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record SaveResult(
            int saved,
            int skipped,
            int unknown
    ) {}

    @Transactional
    public SaveResult upsertAll(List<Announcement> announcements) {

        if (announcements == null || announcements.isEmpty()) {
            return new SaveResult(0, 0, 0);
        }

        String sql = """
                INSERT INTO neat_bid_announcement (
                    etn_bid_no,
                    dog_addr,
                    bgng_prc,
                    lmt_cndtn_cd_dtl
                )
                SELECT
                    b.etn_bid_no,
                    ?,
                    ?,
                    ?
                FROM neat_bid b
                WHERE b.etn_bid_no = ?
                  AND BTRIM(b.dmd_organ_nm) = BTRIM(?)

                ON CONFLICT (etn_bid_no)
                DO UPDATE SET
                    dog_addr = COALESCE(
                        EXCLUDED.dog_addr,
                        neat_bid_announcement.dog_addr
                    ),
                    bgng_prc = COALESCE(
                        EXCLUDED.bgng_prc,
                        neat_bid_announcement.bgng_prc
                    ),
                    lmt_cndtn_cd_dtl = COALESCE(
                        EXCLUDED.lmt_cndtn_cd_dtl,
                        neat_bid_announcement.lmt_cndtn_cd_dtl
                    ),
                    last_collected_at = NOW()
                """;

        int[] results = jdbcTemplate.batchUpdate(
                sql,
                new BatchPreparedStatementSetter() {

                    @Override
                    public void setValues(
                            PreparedStatement ps,
                            int i
                    ) throws SQLException {

                        Announcement item = announcements.get(i);

                        ps.setString(1, item.dogAddr());
                        ps.setBigDecimal(2, item.bgngPrc());
                        ps.setString(3, item.lmtCndtnCdDtl());
                        ps.setString(4, item.etnBidNo());
                        ps.setString(5, item.dmdOrganNm());
                    }

                    @Override
                    public int getBatchSize() {
                        return announcements.size();
                    }
                }
        );

        int saved = 0;
        int skipped = 0;
        int unknown = 0;

        for (int result : results) {
            if (result > 0) {
                saved++;
            } else if (result == 0) {
                skipped++;
            } else if (result == Statement.SUCCESS_NO_INFO) {
                unknown++;
            } else {
                throw new IllegalStateException(
                        "입찰공고 저장 실패: " + result
                );
            }
        }

        return new SaveResult(saved, skipped, unknown);
    }
}
