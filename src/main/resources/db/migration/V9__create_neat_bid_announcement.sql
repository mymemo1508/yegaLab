
-- V9: NeaT 입찰공고 상세정보 저장

CREATE TABLE neat_bid_announcement (
    etn_bid_no VARCHAR(64) PRIMARY KEY
        REFERENCES neat_bid(etn_bid_no),

    -- 납품장소 주소
    dog_addr TEXT,

    -- 기초가격
    bgng_prc NUMERIC(20, 2),

    -- 지역제한 조건
    lmt_cndtn_cd_dtl TEXT,

    -- 수집 시각
    first_collected_at TIMESTAMPTZ NOT NULL
        DEFAULT NOW(),

    last_collected_at TIMESTAMPTZ NOT NULL
        DEFAULT NOW(),

    CONSTRAINT chk_bgng_prc_nonnegative
        CHECK (bgng_prc IS NULL OR bgng_prc >= 0)
);

COMMENT ON TABLE neat_bid_announcement IS
'NeaT 입찰공고 API의 납품주소, 기초가격 및 지역제한 정보';

COMMENT ON COLUMN neat_bid_announcement.dog_addr IS
'입찰공고 API dogAddr: 납품장소 주소';
