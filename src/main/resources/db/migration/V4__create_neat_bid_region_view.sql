
-- V4: NeaT 공고 지역 분류 VIEW
CREATE VIEW neat_bid_region_view AS
WITH school_regions AS (
    SELECT
        BTRIM(schul_nm) AS school_name,

        COUNT(*) FILTER (
            WHERE atpt_ofcdc_sc_code = 'F10'
        ) AS gwangju_count,

        COUNT(*) FILTER (
            WHERE atpt_ofcdc_sc_code = 'J10'
        ) AS gyeonggi_count

    FROM neis_school
    WHERE atpt_ofcdc_sc_code IN ('F10', 'J10')
    GROUP BY BTRIM(schul_nm)
)
SELECT
    b.etn_bid_no,
    b.dmd_organ_nm,
    b.bid_nm,

    CASE
        WHEN b.bid_nm ~*
            '(\(경기\)|경기도[[:space:]]*광주|경기[[:space:]]*광주)'
            THEN 'EXCLUDED_GYEONGGI'

        WHEN s.gwangju_count > 0
         AND s.gyeonggi_count > 0
            THEN 'AMBIGUOUS'

        WHEN s.gwangju_count > 1
            THEN 'AMBIGUOUS'

        WHEN s.gwangju_count = 1
            THEN 'GWANGJU_CANDIDATE'

        WHEN s.gyeonggi_count > 0
            THEN 'GYEONGGI_NAME_MATCH'

        ELSE 'UNMATCHED'
    END AS region_status

FROM neat_bid b
LEFT JOIN school_regions s
    ON BTRIM(b.dmd_organ_nm) = s.school_name;

COMMENT ON VIEW neat_bid_region_view IS
'NeaT 공고 지역 분류. F10/J10 학교명 기준 1차 후보이며 소재지 확정 결과는 아님';
