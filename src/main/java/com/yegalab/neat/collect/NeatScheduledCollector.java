
package com.yegalab.neat.collect;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "neat.schedule.enabled",
        havingValue = "true"
)
public class NeatScheduledCollector {

    private static final Logger log =
            LoggerFactory.getLogger(NeatScheduledCollector.class);

    private static final ZoneId KST =
            ZoneId.of("Asia/Seoul");

    private static final int LOOKBACK_DAYS = 30;

    private final NeatCollector neatCollector;

    // 동일 애플리케이션 내 중복 실행 방지
    private final AtomicBoolean running =
            new AtomicBoolean(false);

    public NeatScheduledCollector(
            NeatCollector neatCollector
    ) {
        this.neatCollector = neatCollector;
    }

    // 매일 오전 3시 실행
    @Scheduled(
            cron = "${neat.schedule.cron:0 0 3 * * *}",
            zone = "Asia/Seoul"
    )
    public void collect() {

        if (!running.compareAndSet(false, true)) {
            log.warn("NeaT 수집이 이미 실행 중입니다.");
            return;
        }

        UUID collectionId = UUID.randomUUID();

        LocalDate endDate = LocalDate.now(KST);
        LocalDate startDate =
                endDate.minusDays(LOOKBACK_DAYS);

        try {
            log.info(
                    "NeaT 자동 수집 시작: {}, {} ~ {}",
                    collectionId,
                    startDate,
                    endDate
            );

            List<NeatCollector.CollectedPage> pages =
                    neatCollector.collectAll(
                            collectionId,
                            startDate,
                            endDate,
                            "공산품"
                    );

            long bidCount = pages.stream()
                    .mapToLong(
                            page -> page.response()
                                    .items().size()
                    )
                    .sum();

            log.info(
                    "NeaT 자동 수집 완료: {}, 페이지 {}건, 공고 {}건",
                    collectionId,
                    pages.size(),
                    bidCount
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("NeaT 자동 수집 중단: {}", collectionId, e);

        } catch (IOException | RuntimeException e) {
            log.error("NeaT 자동 수집 실패: {}", collectionId, e);

        } finally {
            running.set(false);
        }
    }
}
