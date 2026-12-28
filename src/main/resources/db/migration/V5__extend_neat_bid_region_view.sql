
-- V5: 광주·경기·전남 학교명 기반 지역 분류

CREATE OR REPLACE VIEW neat_bid_region_view AS
WITH school_regions AS (
    SELECT
        BTRIM(schul_nm) AS school_name,

        COUNT(*) FILTER (
            WHERE atpt_ofcdc_sc_code = 'F10'
        ) AS gwangju_count,

        COUNT(*) FILTER (
            WHERE atpt_ofcdc_sc_code = 'J10'
        ) AS gyeonggi_count,

        COUNT(*) FILTER (
            WHERE atpt_ofcdc_sc_code = 'Q10'
        ) AS jeonnam_count

    FROM neis_school
    WHERE atpt_ofcdc_sc_code IN ('F10', 'J10', 'Q10')
    GROUP BY BTRIM(schul_nm)
)
SELECT
    b.etn_bid_no,
    b.dmd_organ_nm,
    b.bid_nm,

    CASE
        -- 공고명에 경기도 소재가 명시된 경우
        WHEN b.bid_nm ~*
            '(\(경기\)|경기도[[:space:]]*광주|경기[[:space:]]*광주)'
            THEN 'EXCLUDED_GYEONGGI'

        -- 광주와 다른 지역에 같은 학교명이 존재
        WHEN s.gwangju_count > 0
         AND (
             s.gyeonggi_count > 0
             OR s.jeonnam_count > 0
             OR s.gwangju_count > 1
         )
            THEN 'AMBIGUOUS'

        -- 광주에서만 확인된 학교명
        WHEN s.gwangju_count = 1
            THEN 'GWANGJU_CANDIDATE'

        -- 경기도 학교명 일치
        WHEN s.gyeonggi_count > 0
            THEN 'GYEONGGI_NAME_MATCH'

        -- 전남 학교명 일치
        WHEN s.jeonnam_count > 0
            THEN 'JEONNAM_NAME_MATCH'

        -- 학교정보와 일치하지 않음
        ELSE 'UNMATCHED'
    END AS region_status

FROM neat_bid b
LEFT JOIN school_regions s
    ON BTRIM(b.dmd_organ_nm) = s.school_name;

COMMENT ON VIEW neat_bid_region_view IS
'F10/J10/Q10 학교명 기반 지역 분류. 동명 학교를 제외한 1차 후보 판별용';
