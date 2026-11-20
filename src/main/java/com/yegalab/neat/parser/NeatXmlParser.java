
package com.yegalab.neat.parser;

import com.yegalab.neat.model.NeatBid;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

@Component
public class NeatXmlParser {

    // 1. 기존 페이지 파싱 기능 유지
    public ParsedPage parse(String rawXml) {
        Element root = readRoot(rawXml);
        validateResult(root);

        int totalCount = Integer.parseInt(
                requiredText(root, "totalCount")
        );
        int pageNo = Integer.parseInt(
                requiredText(root, "pageNo")
        );
        int numOfRows = Integer.parseInt(
                requiredText(root, "numOfRows")
        );

        if (totalCount < 0 || numOfRows < 1) {
            throw new IllegalArgumentException(
                    "XML의 건수 또는 페이지 정보가 올바르지 않습니다."
            );
        }

        List<BidItem> items = new ArrayList<>();
        NodeList itemNodes = root.getElementsByTagName("item");

        for (int i = 0; i < itemNodes.getLength(); i++) {
            Element item = (Element) itemNodes.item(i);

            items.add(new BidItem(
                    requiredText(item, "etnBidNo"),
                    text(item, "bidNm"),
                    text(item, "dmdOrganNm")
            ));
        }

        return new ParsedPage(
                totalCount,
                pageNo,
                numOfRows,
                List.copyOf(items),
                rawXml
        );
    }

    // 2. 신규: XML에서 14개 공고 필드 추출
    public List<NeatBid> parseBids(String rawXml) {
        Element root = readRoot(rawXml);
        validateResult(root);

        List<NeatBid> bids = new ArrayList<>();
        NodeList itemNodes = root.getElementsByTagName("item");

        for (int i = 0; i < itemNodes.getLength(); i++) {
            Element item = (Element) itemNodes.item(i);

            NeatBid bid = new NeatBid(
                    requiredText(item, "etnBidNo"),
                    text(item, "bidNm"),
                    text(item, "bizSortNm"),
                    text(item, "cntrctFormNm"),
                    text(item, "limitConditionNm"),
                    text(item, "dmdOrganNm"),
                    parseDateTime(
                            text(item, "bidOpenDt"),
                            "bidOpenDt"
                    ),
                    text(item, "bidOpenHh"),
                    text(item, "bidRstSortNm"),
                    text(item, "plnprcType"),
                    parseAmount(
                            text(item, "etnBidPlnprc")
                    ),
                    text(item, "instGbNm"),
                    parseDate(
                            text(item, "sucbdDt"),
                            "sucbdDt"
                    ),
                    parseDate(
                            text(item, "dmRegDt"),
                            "dmRegDt"
                    )
            );

            bids.add(bid);
        }

        return List.copyOf(bids);
    }

    // 3. 공통: 보안 설정을 적용하여 XML 읽기
    private Element readRoot(String rawXml) {
        if (rawXml == null || rawXml.isBlank()) {
            throw new IllegalArgumentException(
                    "XML 응답이 비어 있습니다."
            );
        }

        try {
            DocumentBuilderFactory factory =
                    DocumentBuilderFactory.newDefaultInstance();

            factory.setFeature(
                    XMLConstants.FEATURE_SECURE_PROCESSING,
                    true
            );
            factory.setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl",
                    true
            );
            factory.setAttribute(
                    XMLConstants.ACCESS_EXTERNAL_DTD,
                    ""
            );
            factory.setAttribute(
                    XMLConstants.ACCESS_EXTERNAL_SCHEMA,
                    ""
            );
            factory.setXIncludeAware(false);

            var builder = factory.newDocumentBuilder();
            var document = builder.parse(
                    new InputSource(new StringReader(rawXml))
            );

            return document.getDocumentElement();

        } catch (ParserConfigurationException
                 | SAXException
                 | IOException e) {
            throw new IllegalArgumentException(
                    "NeaT XML 응답을 읽을 수 없습니다.",
                    e
            );
        }
    }

    // 4. 공통: API 응답 코드 확인
    private void validateResult(Element root) {
        String resultCode = requiredText(root, "resultCode");

        if (!"00".equals(resultCode)) {
            throw new IllegalArgumentException(
                    "NeaT API가 정상 응답하지 않았습니다. 코드: "
                            + resultCode
            );
        }
    }

    // 5. 공통: XML 태그의 값 읽기
    private String text(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);

        if (nodes.getLength() == 0) {
            return "";
        }

        return nodes.item(0).getTextContent().trim();
    }

    private String requiredText(Element parent, String tagName) {
        String value = text(parent, tagName);

        if (value.isBlank()) {
            throw new IllegalArgumentException(
                    "XML 필수 항목이 비어 있습니다: " + tagName
            );
        }

        return value;
    }

    // 6. 신규: 금액 문자열을 BigDecimal로 변환
    private BigDecimal parseAmount(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return new BigDecimal(
                    value.replace(",", "").trim()
            );
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "금액 형식이 올바르지 않습니다: " + value,
                    e
            );
        }
    }

    // 7. 신규: 날짜와 시간을 LocalDateTime으로 변환
    private LocalDateTime parseDateTime(
            String value,
            String fieldName
    ) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.trim();

        try {
            if (normalized.matches("\\d{8}")) {
                return LocalDate.parse(
                        normalized,
                        DateTimeFormatter.BASIC_ISO_DATE
                ).atStartOfDay();
            }

            if (normalized.matches("\\d{12}")) {
                return LocalDateTime.parse(
                        normalized,
                        DateTimeFormatter.ofPattern("yyyyMMddHHmm")
                );
            }

            if (normalized.matches("\\d{14}")) {
                return LocalDateTime.parse(
                        normalized,
                        DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                );
            }

            if (normalized.matches("\\d{4}-\\d{2}-\\d{2}")) {
                return LocalDate.parse(normalized)
                        .atStartOfDay();
            }

            return LocalDateTime.parse(
                    normalized.replace(' ', 'T')
            );

        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    fieldName + " 날짜 형식이 올바르지 않습니다: "
                            + value,
                    e
            );
        }
    }

    // 8. 신규: 날짜 문자열을 LocalDate로 변환
    private LocalDate parseDate(
            String value,
            String fieldName
    ) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.trim();

        try {
            if (normalized.matches("\\d{8}")) {
                return LocalDate.parse(
                        normalized,
                        DateTimeFormatter.BASIC_ISO_DATE
                );
            }

            if (normalized.matches("\\d{4}-\\d{2}-\\d{2}")) {
                return LocalDate.parse(normalized);
            }

            LocalDateTime dateTime = parseDateTime(
                    normalized,
                    fieldName
            );

            return dateTime.toLocalDate();

        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    fieldName + " 날짜 형식이 올바르지 않습니다: "
                            + value,
                    e
            );
        }
    }

    // 9. 기존 데이터 구조 유지
    public record BidItem(
            String etnBidNo,
            String bidNm,
            String dmdOrganNm
    ) {
    }

    public record ParsedPage(
            int totalCount,
            int responsePageNo,
            int numOfRows,
            List<BidItem> items,
            String rawXml
    ) {
    }
}
