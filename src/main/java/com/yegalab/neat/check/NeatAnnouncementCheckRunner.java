
package com.yegalab.neat.check;

import com.yegalab.neat.collect.NeatAnnouncementCollector;
import com.yegalab.neat.collect.NeatAnnouncementCollector.CollectionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@ConditionalOnProperty(
        prefix = "neat.announcement.check",
        name = "enabled",
        havingValue = "true"
)
public class NeatAnnouncementCheckRunner
        implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(
                    NeatAnnouncementCheckRunner.class
            );

    private final NeatAnnouncementCollector collector;

    public NeatAnnouncementCheckRunner(
            NeatAnnouncementCollector collector
    ) {
        this.collector = collector;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {

        String etnBidNo = "E260819-652799-0";

        log.info("[NeaT 공고 테스트] 수집 시작: {}", etnBidNo);

        CollectionResult result = collector.collectOne(
                etnBidNo,
                "금당중학교",
                LocalDate.of(2026, 8, 19),
                LocalDate.of(2026, 8, 21)
        );

        log.info(
                "[NeaT 공고 테스트] found={}, saved={}, "
                        + "skipped={}, unknown={}, pages={}",
                result.found(),
                result.saved(),
                result.skipped(),
                result.unknown(),
                result.searchedPages()
        );

        if (!result.found()
                || result.saved() != 1
                || result.skipped() != 0
                || result.unknown() != 0) {

            throw new IllegalStateException(
                    "입찰공고 테스트 적재 결과 확인 필요: "
                            + etnBidNo
            );
        }

        log.info("[NeaT 공고 테스트] 적재 완료: {}", etnBidNo);
    }
}
