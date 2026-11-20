
package com.yegalab.neat.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record NeatBid(
        String etnBidNo,
        String bidNm,
        String bizSortNm,
        String cntrctFormNm,
        String limitConditionNm,
        String dmdOrganNm,
        LocalDateTime bidOpenDt,
        String bidOpenHh,
        String bidRstSortNm,
        String plnprcType,
        BigDecimal etnBidPlnprc,
        String instGbNm,
        LocalDate sucbdDt,
        LocalDate dmRegDt
) {
}
