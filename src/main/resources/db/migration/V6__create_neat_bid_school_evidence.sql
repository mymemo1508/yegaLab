
-- V6: NeaT 공고와 NEIS 학교 매칭 근거

CREATE TABLE neat_bid_school_evidence (

    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- NeaT 공고번호
    etn_bid_no VARCHAR(64) NOT NULL
        REFERENCES neat_bid(etn_bid_no),

    -- NEIS 공식 학교코드
    sd_schul_code VARCHAR(20) NOT NULL
        REFERENCES neis_school(sd_schul_code),

    -- 증거 종류
    evidence_type VARCHAR(30) NOT NULL,

    -- 공고에서 확인한 값
    observed_value TEXT NOT NULL,

    -- NEIS 기준정보의 값
    reference_value TEXT NOT NULL,

    -- 증거 출처
    source_reference TEXT NOT NULL,

    -- 증거 비교 결과
    evidence_result VARCHAR(20) NOT NULL
        CHECK (
            evidence_result IN ('MATCH', 'MISMATCH')
        ),

    -- 최종 검토 상태
    review_status VARCHAR(20) NOT NULL
        DEFAULT 'PENDING'
        CHECK (
            review_status IN (
                'PENDING',
                'CONFIRMED',
                'REJECTED'
            )
        ),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_bid_school_evidence UNIQUE (
        etn_bid_no,
        sd_schul_code,
        evidence_type,
        source_reference
    )
);

CREATE INDEX idx_bid_school_evidence_status
ON neat_bid_school_evidence (
    review_status,
    etn_bid_no
);

COMMENT ON TABLE neat_bid_school_evidence IS
'NeaT 공고와 NEIS 학교 간 지역 판별 근거 및 검토 상태';
