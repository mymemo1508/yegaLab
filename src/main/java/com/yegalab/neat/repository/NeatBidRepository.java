
package com.yegalab.neat.repository;

import com.yegalab.neat.model.NeatBid;

import java.sql.Types;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class NeatBidRepository {

    // 1. PostgreSQL UPSERT SQL
    private static final String UPSERT_SQL = """
            INSERT INTO neat_bid (
                etn_bid_no,
                bid_nm,
                biz_sort_nm,
                cntrct_form_nm,
                limit_condition_nm,
                dmd_organ_nm,
                bid_open_dt,
                bid_open_hh,
                bid_rst_sort_nm,
                plnprc_type,
                etn_bid_plnprc,
                inst_gb_nm,
                sucbd_dt,
                dm_reg_dt,
                last_collection_id,
                last_requested_page_no
            )
            VALUES (
                ?, ?, ?, ?, ?, ?,
                ?, ?, ?, ?, ?, ?,
                ?, ?, ?, ?
            )
            ON CONFLICT (etn_bid_no)
            DO UPDATE SET
                bid_nm = EXCLUDED.bid_nm,
                biz_sort_nm = EXCLUDED.biz_sort_nm,
                cntrct_form_nm = EXCLUDED.cntrct_form_nm,
                limit_condition_nm = EXCLUDED.limit_condition_nm,
                dmd_organ_nm = EXCLUDED.dmd_organ_nm,
                bid_open_dt = EXCLUDED.bid_open_dt,
                bid_open_hh = EXCLUDED.bid_open_hh,
                bid_rst_sort_nm = EXCLUDED.bid_rst_sort_nm,
                plnprc_type = EXCLUDED.plnprc_type,
                etn_bid_plnprc = EXCLUDED.etn_bid_plnprc,
                inst_gb_nm = EXCLUDED.inst_gb_nm,
                sucbd_dt = EXCLUDED.sucbd_dt,
                dm_reg_dt = EXCLUDED.dm_reg_dt,
                last_collection_id = EXCLUDED.last_collection_id,
                last_requested_page_no =
                    EXCLUDED.last_requested_page_no,
                last_seen_at = NOW()
            """;

    private final JdbcTemplate jdbcTemplate;

    // 2. 생성자 주입
    public NeatBidRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // 3. 페이지 단위 UPSERT
    @Transactional
    public void upsertAll(
            List<NeatBid> bids,
            UUID collectionId,
            int requestedPageNo
    ) {
        Objects.requireNonNull(bids, "공고 목록은 null일 수 없습니다.");
        Objects.requireNonNull(collectionId, "수집 ID는 필수입니다.");

        if (requestedPageNo < 1) {
            throw new IllegalArgumentException(
                    "페이지 번호는 1 이상이어야 합니다."
            );
        }

        if (bids.isEmpty()) {
            return;
        }

        // 4. 최대 100건씩 배치 처리
        jdbcTemplate.batchUpdate(
                UPSERT_SQL,
                bids,
                100,
                (ps, bid) -> {
                    ps.setString(1, bid.etnBidNo());
                    ps.setString(2, bid.bidNm());
                    ps.setString(3, bid.bizSortNm());
                    ps.setString(4, bid.cntrctFormNm());
                    ps.setString(5, bid.limitConditionNm());
                    ps.setString(6, bid.dmdOrganNm());

                    ps.setObject(
                            7,
                            bid.bidOpenDt(),
                            Types.TIMESTAMP
                    );

                    ps.setString(8, bid.bidOpenHh());
                    ps.setString(9, bid.bidRstSortNm());
                    ps.setString(10, bid.plnprcType());

                    ps.setObject(
                            11,
                            bid.etnBidPlnprc(),
                            Types.NUMERIC
                    );

                    ps.setString(12, bid.instGbNm());

                    ps.setObject(
                            13,
                            bid.sucbdDt(),
                            Types.DATE
                    );

                    ps.setObject(
                            14,
                            bid.dmRegDt(),
                            Types.DATE
                    );

                    ps.setObject(15, collectionId);
                    ps.setInt(16, requestedPageNo);
                }
        );
    }
}
