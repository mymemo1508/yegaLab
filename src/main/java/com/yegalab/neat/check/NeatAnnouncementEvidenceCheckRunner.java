
package com.yegalab.neat.check;

import com.yegalab.neat.service.NeatAnnouncementEvidenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "neat.announcement.evidence",
        name = "enabled",
        havingValue = "true"
)
public class NeatAnnouncementEvidenceCheckRunner
        implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(
                    NeatAnnouncementEvidenceCheckRunner.class
            );

    private final NeatAnnouncementEvidenceService evidenceService;

    public NeatAnnouncementEvidenceCheckRunner(
            NeatAnnouncementEvidenceService evidenceService
    ) {
        this.evidenceService = evidenceService;
    }

    @Override
    public void run(ApplicationArguments args) {

        log.info("[주소 검증] 근거 자동 생성 시작");

        int inserted = evidenceService.generatePendingEvidence();

        log.info(
                "[주소 검증] 신규 PENDING 근거 생성={}건",
                inserted
        );

        log.info("[주소 검증] 작업 완료");
    }
}
