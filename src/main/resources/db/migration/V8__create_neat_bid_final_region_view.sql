
-- V8: 검증된 학교코드 우선 지역 분류

CREATE VIEW neat_bid_final_region_view AS

SELECT
    m.etn_bid_no,
    m.dmd_organ_nm,
    b.bid_nm,

    -- 기존 학교명 기반 분류
    m.region_status AS original_region_status,

    -- 증거 검토 상태
    m.match_status,
    m.matched_school_code,

    -- 확정된 학교의 교육청 코드
    s.atpt_ofcdc_sc_code AS confirmed_region_code,

    -- 최종 지역 분류
    CASE
        -- 서로 다른 학교가 동시에 확정된 경우
        WHEN m.match_status = 'CONFLICT'
            THEN 'REVIEW_REQUIRED'

        -- 확정 학교의 기준정보가 없거나
        -- 경기 명시 공고와 확정 지역이 충돌하는 경우
        WHEN m.match_status = 'CONFIRMED'
         AND (
             s.sd_schul_code IS NULL
             OR (
                 m.region_status = 'EXCLUDED_GYEONGGI'
                 AND s.atpt_ofcdc_sc_code <> 'J10'
             )
         )
            THEN 'REVIEW_REQUIRED'

        -- 공식 학교코드로 지역이 확정된 경우
        WHEN m.match_status = 'CONFIRMED'
         AND s.atpt_ofcdc_sc_code = 'F10'
            THEN 'GWANGJU_CONFIRMED'

        WHEN m.match_status = 'CONFIRMED'
         AND s.atpt_ofcdc_sc_code = 'J10'
            THEN 'GYEONGGI_CONFIRMED'

        WHEN m.match_status = 'CONFIRMED'
         AND s.atpt_ofcdc_sc_code = 'Q10'
            THEN 'JEONNAM_CONFIRMED'

        WHEN m.match_status = 'CONFIRMED'
            THEN 'OTHER_REGION_CONFIRMED'

        -- 검토 중인 증거가 있는 경우
        WHEN m.match_status = 'PENDING'
            THEN 'EVIDENCE_PENDING'

        -- 미확정 공고는 기존 분류 유지
        ELSE m.region_status

    END AS final_region_status

FROM neat_bid_school_match_view m

JOIN neat_bid b
    ON m.etn_bid_no = b.etn_bid_no

LEFT JOIN neis_school s
    ON m.matched_school_code = s.sd_schul_code;

COMMENT ON VIEW neat_bid_final_region_view IS
'학교명 기반 지역 후보와 검토 완료 학교코드를 통합한 지역 분류 VIEW';
