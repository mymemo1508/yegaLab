CREATE TABLE neat_raw_page (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    collection_id UUID NOT NULL,
    requested_page_no INTEGER NOT NULL
        CHECK (requested_page_no >= 1),
    attempt_no INTEGER NOT NULL DEFAULT 1
        CHECK (attempt_no >= 1),

    source_endpoint TEXT NOT NULL,
    query_start_date DATE NOT NULL,
    query_end_date DATE NOT NULL,
    use_organ_nm TEXT NOT NULL,
    bid_nm TEXT NOT NULL DEFAULT '',
    requested_num_of_rows INTEGER NOT NULL
        CHECK (requested_num_of_rows >= 1),

    http_status SMALLINT NOT NULL
        CHECK (http_status BETWEEN 100 AND 599),
    received_at TIMESTAMPTZ NOT NULL,
    raw_xml TEXT NOT NULL,

    stored_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_neat_raw_page_date_range
        CHECK (query_start_date <= query_end_date),

    CONSTRAINT uq_neat_raw_page_attempt
        UNIQUE (
            collection_id,
            requested_page_no,
            attempt_no
        )
);