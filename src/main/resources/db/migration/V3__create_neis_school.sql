
-- V3: NEIS 학교 기준정보
CREATE TABLE neis_school (
    sd_schul_code VARCHAR(20) PRIMARY KEY,
    atpt_ofcdc_sc_code VARCHAR(10) NOT NULL,
    atpt_ofcdc_sc_nm TEXT,
    schul_nm TEXT NOT NULL,
    schul_knd_sc_nm TEXT,
    lctn_sc_nm TEXT,
    org_rdnma TEXT,
    load_dtm VARCHAR(8),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 교육청 코드와 학교명으로 검색
CREATE INDEX idx_neis_school_region_name
ON neis_school (
    atpt_ofcdc_sc_code,
    schul_nm
);

COMMENT ON TABLE neis_school
IS 'NEIS 공식 학교 기준정보. 학교 소재지 및 공고 지역 식별용';
