
-- V2: 개별 NeaT 낙찰 공고 저장
CREATE TABLE neat_bid (
    etn_bid_no VARCHAR(64) PRIMARY KEY,
    bid_nm TEXT,
    biz_sort_nm TEXT,
    cntrct_form_nm TEXT,
    limit_condition_nm TEXT,
    dmd_organ_nm TEXT,
    bid_open_dt TIMESTAMP,
    bid_open_hh VARCHAR(10),
    bid_rst_sort_nm TEXT,
    plnprc_type TEXT,
    etn_bid_plnprc NUMERIC(20, 2),
    inst_gb_nm TEXT,
    sucbd_dt DATE,
    dm_reg_dt DATE,

    -- 수집 출처 및 관리 정보
    last_collection_id UUID NOT NULL,
    last_requested_page_no INTEGER NOT NULL,
    first_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON COLUMN neat_bid.etn_bid_plnprc
IS 'NeaT API 원본 금액. 실제 낙찰금액 아님. 정확한 가격 유형 추가 검증 필요.';

COMMENT ON TABLE neat_bid
IS 'NeaT 낙찰정보 API 개별 공고 최신 상태';
