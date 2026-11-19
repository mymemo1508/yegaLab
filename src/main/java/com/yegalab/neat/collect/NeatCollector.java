package com.yegalab.neat.collect;

import com.yegalab.neat.client.NeatApiClient;
import com.yegalab.neat.client.NeatApiClient.RawResponse;
import com.yegalab.neat.config.NeatApiProperties;
import com.yegalab.neat.parser.NeatXmlParser;
import com.yegalab.neat.parser.NeatXmlParser.ParsedPage;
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

    public NeatCollector(
            NeatApiClient neatApiClient,
            NeatXmlParser neatXmlParser,
            NeatApiProperties properties,
            NeatRawPageRepository repository
    ) {
        this.neatApiClient = neatApiClient;
        this.neatXmlParser = neatXmlParser;
        this.properties = properties;
        this.repository = repository;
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

            RawResponse raw = neatApiClient.fetchRawPage(
                    requestedPage,
                    startDate,
                    endDate,
                    bidName
            );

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

            if (raw.httpStatus() != 200) {
                throw new IOException(
                        "원본 저장 후 HTTP 오류로 중단했습니다. 요청 페이지: "
                                + requestedPage
                                + ", HTTP 상태: " + raw.httpStatus()
                );
            }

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

            List<String> bidNumbers = page.items().stream()
                    .map(NeatXmlParser.BidItem::etnBidNo)
                    .toList();

            if (!bidNumbers.isEmpty() && !seenPages.add(bidNumbers)) {
                throw new IllegalStateException(
                        "동일한 공고 목록이 반복되었습니다. 요청 페이지: "
                                + requestedPage
                );
            }

            collectedPages.add(new CollectedPage(
                    requestedPage,
                    raw.receivedAt(),
                    page
            ));

            System.out.println(
                    "NeaT 수집 검증: "
                            + requestedPage + "/" + totalPages
                            + "페이지, 공고 " + page.items().size() + "건"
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