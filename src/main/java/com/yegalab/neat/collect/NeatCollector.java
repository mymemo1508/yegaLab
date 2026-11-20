
package com.yegalab.neat.collect;

import com.yegalab.neat.client.NeatApiClient;
import com.yegalab.neat.client.NeatApiClient.RawResponse;
import com.yegalab.neat.config.NeatApiProperties;
import com.yegalab.neat.model.NeatBid; // [추가]
import com.yegalab.neat.parser.NeatXmlParser;
import com.yegalab.neat.parser.NeatXmlParser.ParsedPage;
import com.yegalab.neat.repository.NeatBidRepository; // [추가]
import com.yegalab.neat.repository.NeatRawPageRepository;
import com.yegalab.neat.repository.NeatRawPageRepository.RawPage;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

@Component
public class NeatCollector {

    private final NeatApiClient neatApiClient;
    private final NeatXmlParser neatXmlParser;
    private final NeatApiProperties properties;
    private final NeatRawPageRepository repository;

    // [추가] 공고별 최신 데이터 저장 Repository
    private final NeatBidRepository neatBidRepository;

    public NeatCollector(
            NeatApiClient neatApiClient,
            NeatXmlParser neatXmlParser,
            NeatApiProperties properties,
            NeatRawPageRepository repository,
            NeatBidRepository neatBidRepository // [추가]
    ) {
        this.neatApiClient = neatApiClient;
        this.neatXmlParser = neatXmlParser;
        this.properties = properties;
        this.repository = repository;
        this.neatBidRepository = neatBidRepository; // [추가]
    }

    public List<CollectedPage> collectAll(
            UUID collectionId,
            LocalDate startDate,
            LocalDate endDate,
            String bidName
    ) throws IOException, InterruptedException {

        List<CollectedPage> collectedPages = new ArrayList<>();
        Set<List<String>> seenPages = new HashSet<>();

        int pageSize = properties.numOfRows();
        int expectedTotal = 0;
        int totalPages = 1;

        System.out.println("NeaT 수집 회차: " + collectionId);

        for (int requestedPage = 1;
             requestedPage <= totalPages;
             requestedPage++) {

            // 1. NeaT API 페이지 요청 (기존)
            RawResponse raw = neatApiClient.fetchRawPage(
                    requestedPage,
                    startDate,
                    endDate,
                    bidName
            );

            // 2. 원본 XML 저장 (기존)
            RawPage rawPage = new RawPage(
                    collectionId,
                    requestedPage,
                    1,
                    properties.endpoint(),
                    startDate,
                    endDate,
                    properties.useOrganNm(),
                    bidName,
                    pageSize,
                    raw.httpStatus(),
                    raw.receivedAt(),
                    raw.rawXml()
            );

            int insertedCount = repository.save(rawPage);

            if (insertedCount != 1) {
                throw new IllegalStateException(
                        "원본 저장 건수가 올바르지 않습니다. 요청 페이지: "
                                + requestedPage
                );
            }

            System.out.println(
                    "NeaT 원본 저장: " + requestedPage
                            + "페이지, HTTP " + raw.httpStatus()
            );

            // 3. HTTP 상태 검증 (기존)
            if (raw.httpStatus() != 200) {
                throw new IOException(
                        "원본 저장 후 HTTP 오류로 중단했습니다. 요청 페이지: "
                                + requestedPage
                                + ", HTTP 상태: " + raw.httpStatus()
                );
            }

            // 4. 페이지 XML 파싱 (기존)
            ParsedPage page = neatXmlParser.parse(raw.rawXml());

            if (requestedPage == 1) {
                expectedTotal = page.totalCount();

                totalPages = Math.max(
                        1,
                        (int) (
                                ((long) expectedTotal + pageSize - 1)
                                        / pageSize
                        )
                );
            }

            // 5. 페이지 정보 검증 (기존)
            if (page.totalCount() != expectedTotal
                    || page.numOfRows() != pageSize) {
                throw new IllegalStateException(
                        "조회 건수 또는 페이지 크기가 예상과 다릅니다. 요청 페이지: "
                                + requestedPage
                );
            }

            int expectedItems = (int) Math.min(
                    pageSize,
                    (long) expectedTotal
                            - (requestedPage - 1L) * pageSize
            );

            if (page.items().size() != expectedItems) {
                throw new IllegalStateException(
                        "요청 페이지 " + requestedPage
                                + "의 공고 수가 예상과 다릅니다. 예상: "
                                + expectedItems
                                + ", 실제: " + page.items().size()
                );
            }

            // 6. 중복 페이지 검증 (기존)
            List<String> bidNumbers = page.items().stream()
                    .map(NeatXmlParser.BidItem::etnBidNo)
                    .toList();

            if (!bidNumbers.isEmpty()
                    && !seenPages.add(bidNumbers)) {
                throw new IllegalStateException(
                        "동일한 공고 목록이 반복되었습니다. 요청 페이지: "
                                + requestedPage
                );
            }

            // ====================================
            // [추가] 개별 공고 14개 필드 파싱 및 저장
            // ====================================

            // 7. XML에서 개별 공고 추출
            List<NeatBid> bids =
                    neatXmlParser.parseBids(raw.rawXml());

            // 8. 기존 파서와 신규 파서 결과 비교
            if (bids.size() != page.items().size()) {
                throw new IllegalStateException(
                        "공고 파싱 건수가 일치하지 않습니다. 요청 페이지: "
                                + requestedPage
                );
            }

            // 9. 공고별 UPSERT 실행
            neatBidRepository.upsertAll(
                    bids,
                    collectionId,
                    requestedPage
            );

            System.out.println(
                    "NeaT 공고 UPSERT 완료: "
                            + requestedPage
                            + "페이지, " + bids.size() + "건"
            );

            // ====================================
            // 기존 수집 결과 기록
            // ====================================

            collectedPages.add(new CollectedPage(
                    requestedPage,
                    raw.receivedAt(),
                    page
            ));

            System.out.println(
                    "NeaT 수집 검증: "
                            + requestedPage + "/" + totalPages
                            + "페이지, 공고 "
                            + page.items().size() + "건"
            );
        }

        return List.copyOf(collectedPages);
    }

    public record CollectedPage(
            int requestedPageNo,
            Instant receivedAt,
            ParsedPage response
    ) {
    }
}
