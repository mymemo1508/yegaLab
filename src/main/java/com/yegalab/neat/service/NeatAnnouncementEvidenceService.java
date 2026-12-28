
package com.yegalab.neat.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NeatAnnouncementEvidenceService {

    private final JdbcTemplate jdbcTemplate;

    public NeatAnnouncementEvidenceService(
            JdbcTemplate jdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public int generatePendingEvidence() {

        String sql = """
                WITH addresses AS (
                    SELECT
                        a.etn_bid_no,
                        s.sd_schul_code,
                        a.dog_addr,
                        s.org_rdnma,

                        REGEXP_REPLACE(
                            BTRIM(a.dog_addr),
                            '[[:space:]]+', '', 'g'
                        ) AS neat_compact,

                        REGEXP_REPLACE(
                            BTRIM(s.org_rdnma),
                            '[[:space:]]+', '', 'g'
                        ) AS neis_compact

                    FROM neat_bid_announcement a

                    JOIN neat_bid b
                        ON a.etn_bid_no = b.etn_bid_no

                    JOIN neat_bid_final_region_view v
                        ON a.etn_bid_no = v.etn_bid_no

                    JOIN neis_school s
                        ON BTRIM(b.dmd_organ_nm)
                         = BTRIM(s.schul_nm)

                    WHERE v.final_region_status IN (
                        'GWANGJU_CANDIDATE',
                        'AMBIGUOUS',
                        'EVIDENCE_PENDING'
                    )
                    AND NULLIF(BTRIM(a.dog_addr), '') IS NOT NULL
                    AND NULLIF(BTRIM(s.org_rdnma), '') IS NOT NULL
                ),

                normalized AS (
                    SELECT
                        *,

                        SUBSTRING(
                            neat_compact FROM
                            '^(.+(?:로|길)[0-9]+(?:-[0-9]+)?)'
                        ) AS neat_road_address,

                        SUBSTRING(
                            neis_compact FROM
                            '^(.+(?:로|길)[0-9]+(?:-[0-9]+)?)'
                        ) AS neis_road_address

                    FROM addresses
                ),

                classified AS (
                    SELECT
                        *,

                        CASE
                            -- 공백 제거 후 전체 주소 일치
                            WHEN neat_compact = neis_compact
                                THEN 'DELIVERY_ADDRESS'

                            -- 도로명과 건물번호 일치
                            WHEN neat_road_address IS NOT NULL
                             AND neis_road_address IS NOT NULL
                             AND neat_road_address = neis_road_address
                                THEN 'DELIVERY_ADDRESS_ROAD_NUMBER'

                            ELSE NULL
                        END AS evidence_type

                    FROM normalized
                ),

                unique_matches AS (
                    SELECT
                        *,

                        COUNT(*) OVER (
                            PARTITION BY etn_bid_no
                        ) AS match_count

                    FROM classified
                    WHERE evidence_type IS NOT NULL
                )

                INSERT INTO neat_bid_school_evidence (
                    etn_bid_no,
                    sd_schul_code,
                    evidence_type,
                    observed_value,
                    reference_value,
                    source_reference,
                    evidence_result,
                    review_status
                )

                SELECT
                    etn_bid_no,
                    sd_schul_code,
                    evidence_type,
                    dog_addr,
                    org_rdnma,
                    'NEAT_ANNOUNCEMENT_API:eaTBidListN3',
                    'MATCH',
                    'PENDING'

                FROM unique_matches

                -- 매칭되는 학교가 유일한 경우에만 저장
                WHERE match_count = 1

                ON CONFLICT (
                    etn_bid_no,
                    sd_schul_code,
                    evidence_type,
                    source_reference
                )
                DO NOTHING
                """;

        return jdbcTemplate.update(sql);
    }
}
