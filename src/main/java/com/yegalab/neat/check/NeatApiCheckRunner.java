package com.yegalab.neat.check;

import com.yegalab.neat.collect.NeatCollector;
import com.yegalab.neat.repository.NeatRawPageRepository;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "neat.check.enabled",
        havingValue = "true"
)
public class NeatApiCheckRunner implements ApplicationRunner {

    private final NeatCollector neatCollector;
    private final NeatRawPageRepository repository;

    public NeatApiCheckRunner(
            NeatCollector neatCollector,
            NeatRawPageRepository repository
    ) {
        this.neatCollector = neatCollector;
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        UUID collectionId = UUID.randomUUID();

        System.out.println("===== NeaT 전체 수집·저장 시작 =====");
        System.out.println("수집 회차: " + collectionId);

        try {
            List<NeatCollector.CollectedPage> pages =
                    neatCollector.collectAll(
                            collectionId,
                            LocalDate.of(2026, 8, 1),
                            LocalDate.of(2026, 10, 31),
                            "공산품"
                    );

            int expectedTotal = pages.get(0).response().totalCount();

            long collectedCount = pages.stream()
                    .mapToLong(page -> page.response().items().size())
                    .sum();

            long uniqueBidCount = pages.stream()
                    .flatMap(page -> page.response().items().stream())
                    .map(item -> item.etnBidNo())
                    .distinct()
                    .count();

            long savedPageCount =
                    repository.countByCollectionId(collectionId);

            if (savedPageCount != pages.size()) {
                throw new IllegalStateException(
                        "수집한 페이지 수와 DB 저장 페이지 수가 다릅니다."
                );
            }

            System.out.println("===== NeaT 전체 저장 결과 =====");
            System.out.println("수집 회차: " + collectionId);
            System.out.println("정상 검증한 페이지 수: " + pages.size());
            System.out.println("DB 저장 원본 페이지 수: " + savedPageCount);
            System.out.println("API 전체 조회 건수: " + expectedTotal);
            System.out.println("분석한 공고 수: " + collectedCount);
            System.out.println("서로 다른 공고번호 수: " + uniqueBidCount);
            System.out.println(
                    "공고번호 중복 발생 건수: "
                            + (collectedCount - uniqueBidCount)
            );
            System.out.println("===== NeaT 전체 저장 확인 종료 =====");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("NeaT 수집이 중단되었습니다.");

        } catch (IOException e) {
            System.err.println(
                    "NeaT API 통신 또는 HTTP 응답 확인에 실패했습니다."
                            + " 오류 종류: "
                            + e.getClass().getSimpleName()
            );

        } catch (DataAccessException e) {
            System.err.println(
                    "DB 저장 또는 조회에 실패했습니다. 오류 종류: "
                            + e.getClass().getSimpleName()
            );

        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println("NeaT 수집·검증 실패: " + e.getMessage());
        }
    }
}