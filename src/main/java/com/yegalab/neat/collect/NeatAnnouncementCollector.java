
package com.yegalab.neat.collect;

import com.yegalab.neat.client.NeatAnnouncementApiClient;
import com.yegalab.neat.parser.NeatAnnouncementXmlParser;
import com.yegalab.neat.parser.NeatAnnouncementXmlParser.Announcement;
import com.yegalab.neat.repository.NeatAnnouncementRepository;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@Service
public class NeatAnnouncementCollector {

    private static final int PAGE_SIZE = 100;
    private static final int MAX_PAGES = 100;

    private final NeatAnnouncementApiClient apiClient;
    private final NeatAnnouncementXmlParser parser;
    private final NeatAnnouncementRepository repository;

    public NeatAnnouncementCollector(
            NeatAnnouncementApiClient apiClient,
            NeatAnnouncementXmlParser parser,
            NeatAnnouncementRepository repository
    ) {
        this.apiClient = apiClient;
        this.parser = parser;
        this.repository = repository;
    }

    public record CollectionResult(
            String etnBidNo,
            boolean found,
            int saved,
            int skipped,
            int unknown,
            int searchedPages
    ) {}

    public CollectionResult collectOne(
            String etnBidNo,
            String schoolName,
            LocalDate startDate,
            LocalDate endDate
    ) throws IOException, InterruptedException {

        if (etnBidNo == null || etnBidNo.isBlank()) {
            throw new IllegalArgumentException(
                    "공고번호는 필수입니다."
            );
        }

        if (schoolName == null || schoolName.isBlank()) {
            throw new IllegalArgumentException(
                    "학교명은 필수입니다."
            );
        }

        for (int pageNo = 1; pageNo <= MAX_PAGES; pageNo++) {

            // 1. 입찰공고 API 호출
            String xml = apiClient.fetchPage(
                    startDate,
                    endDate,
                    schoolName,
                    pageNo,
                    PAGE_SIZE
            );

            // 2. XML 파싱 및 API 결과코드 검증
            NeatAnnouncementXmlParser.Page page =
                    parser.parse(xml);

            // 3. 공고번호와 기관명이 정확히 일치하는지 확인
            List<Announcement> matched =
                    page.announcements().stream()
                            .filter(item ->
                                    etnBidNo.equals(item.etnBidNo())
                            )
                            .filter(item ->
                                    schoolName.equals(item.dmdOrganNm())
                            )
                            .toList();

            if (!matched.isEmpty()) {

                if (matched.size() > 1) {
                    throw new IllegalStateException(
                            "동일 공고번호 중복 응답: " + etnBidNo
                    );
                }

                // 4. PostgreSQL UPSERT
                NeatAnnouncementRepository.SaveResult result =
                        repository.upsertAll(matched);

                return new CollectionResult(
                        etnBidNo,
                        true,
                        result.saved(),
                        result.skipped(),
                        result.unknown(),
                        pageNo
                );
            }

            // 5. 마지막 페이지 여부 확인
            if (page.announcements().isEmpty()) {
                return notFound(etnBidNo, pageNo);
            }

            Integer totalCount = page.totalCount();

            if (totalCount != null) {

                if ((long) pageNo * PAGE_SIZE >= totalCount) {
                    return notFound(etnBidNo, pageNo);
                }

            } else if (page.announcements().size() < PAGE_SIZE) {
                return notFound(etnBidNo, pageNo);
            }
        }

        throw new IllegalStateException(
                "입찰공고 조회 최대 페이지 초과: " + etnBidNo
        );
    }

    private CollectionResult notFound(
            String etnBidNo,
            int searchedPages
    ) {
        return new CollectionResult(
                etnBidNo,
                false,
                0,
                0,
                0,
                searchedPages
        );
    }
}
