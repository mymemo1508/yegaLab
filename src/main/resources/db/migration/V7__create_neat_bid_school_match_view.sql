
-- V7: 검토된 근거 기반 학교 매핑 VIEW

CREATE VIEW neat_bid_school_match_view AS

WITH evidence_summary AS (
    SELECT
        etn_bid_no,

        COUNT(DISTINCT sd_schul_code) FILTER (
            WHERE evidence_result = 'MATCH'
              AND review_status = 'CONFIRMED'
        ) AS confirmed_school_count,

        MAX(sd_schul_code) FILTER (
            WHERE evidence_result = 'MATCH'
              AND review_status = 'CONFIRMED'
        ) AS confirmed_school_code,

        COUNT(*) FILTER (
            WHERE evidence_result = 'MATCH'
              AND review_status = 'PENDING'
        ) AS pending_count

    FROM neat_bid_school_evidence
    GROUP BY etn_bid_no
)

SELECT
    b.etn_bid_no,
    b.dmd_organ_nm,
    v.region_status,

    CASE
        WHEN e.confirmed_school_count = 1
        THEN e.confirmed_school_code
        ELSE NULL
    END AS matched_school_code,

    CASE
        WHEN e.confirmed_school_count > 1
            THEN 'CONFLICT'

        WHEN e.confirmed_school_count = 1
            THEN 'CONFIRMED'

        WHEN COALESCE(e.pending_count, 0) > 0
            THEN 'PENDING'

        ELSE 'UNMATCHED'
    END AS match_status

FROM neat_bid b
JOIN neat_bid_region_view v
    ON b.etn_bid_no = v.etn_bid_no
LEFT JOIN evidence_summary e
    ON b.etn_bid_no = e.etn_bid_no;

COMMENT ON VIEW neat_bid_school_match_view IS
'검토된 증거를 기반으로 NeaT 공고와 NEIS 학교코드를 연결하는 VIEW';
