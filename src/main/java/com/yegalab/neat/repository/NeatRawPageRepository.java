package com.yegalab.neat.repository;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import javax.sql.DataSource;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class NeatRawPageRepository {

    private final JdbcClient jdbcClient;

    public NeatRawPageRepository(DataSource dataSource) {
        this.jdbcClient = JdbcClient.create(dataSource);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int save(RawPage page) {
        if (page.sourceEndpoint().getRawQuery() != null) {
            throw new IllegalArgumentException(
                    "API 주소에는 인증키와 검색조건을 포함하지 마세요."
            );
        }

        return jdbcClient.sql("""
                INSERT INTO neat_raw_page (
                    collection_id,
                    requested_page_no,
                    attempt_no,
                    source_endpoint,
                    query_start_date,
                    query_end_date,
                    use_organ_nm,
                    bid_nm,
                    requested_num_of_rows,
                    http_status,
                    received_at,
                    raw_xml
                ) VALUES (
                    :collectionId,
                    :requestedPageNo,
                    :attemptNo,
                    :sourceEndpoint,
                    :queryStartDate,
                    :queryEndDate,
                    :useOrganNm,
                    :bidNm,
                    :requestedNumOfRows,
                    :httpStatus,
                    :receivedAt,
                    :rawXml
                )
                """)
                .param("collectionId", page.collectionId())
                .param("requestedPageNo", page.requestedPageNo())
                .param("attemptNo", page.attemptNo())
                .param("sourceEndpoint", page.sourceEndpoint().toString())
                .param("queryStartDate", page.queryStartDate())
                .param("queryEndDate", page.queryEndDate())
                .param("useOrganNm", page.useOrganNm())
                .param("bidNm", page.bidNm())
                .param("requestedNumOfRows", page.requestedNumOfRows())
                .param("httpStatus", page.httpStatus())
                .param(
                        "receivedAt",
                        page.receivedAt().atOffset(ZoneOffset.UTC)
                )
                .param("rawXml", page.rawXml())
                .update();
    }

    public long countByCollectionId(UUID collectionId) {
        return jdbcClient.sql("""
                SELECT COUNT(*)
                FROM neat_raw_page
                WHERE collection_id = :collectionId
                """)
                .param("collectionId", collectionId)
                .query(Long.class)
                .single();
    }

    public record RawPage(
            UUID collectionId,
            int requestedPageNo,
            int attemptNo,
            URI sourceEndpoint,
            LocalDate queryStartDate,
            LocalDate queryEndDate,
            String useOrganNm,
            String bidNm,
            int requestedNumOfRows,
            int httpStatus,
            Instant receivedAt,
            String rawXml
    ) {
    }
}