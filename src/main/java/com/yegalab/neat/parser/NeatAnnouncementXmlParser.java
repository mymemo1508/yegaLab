
package com.yegalab.neat.parser;

import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Component
public class NeatAnnouncementXmlParser {

    public record Announcement(
            String etnBidNo,
            String dmdOrganNm,
            String dogAddr,
            BigDecimal bgngPrc,
            String lmtCndtnCdDtl
    ) {}

    public record Page(
            Integer totalCount,
            List<Announcement> announcements
    ) {}

    public Page parse(String xml) {

        if (xml == null || xml.isBlank()) {
            throw new IllegalArgumentException(
                    "입찰공고 API 응답이 비어 있습니다."
            );
        }

        try {
            DocumentBuilderFactory factory =
                    DocumentBuilderFactory.newInstance();

            // 외부 XML 엔티티(XXE) 접근 차단
            factory.setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl",
                    true
            );
            factory.setFeature(
                    XMLConstants.FEATURE_SECURE_PROCESSING,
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
            factory.setExpandEntityReferences(false);

            Document document = factory
                    .newDocumentBuilder()
                    .parse(new InputSource(new StringReader(xml)));

            String resultCode = getValue(
                    document.getDocumentElement(),
                    "resultCode"
            );

            // 공공데이터 API의 정상 응답 코드
            if (!"0".equals(resultCode)
                    && !"00".equals(resultCode)) {

                String resultMsg = getValue(
                        document.getDocumentElement(),
                        "resultMsg"
                );

                throw new IllegalStateException(
                        "입찰공고 API 오류: "
                                + resultCode
                                + " / "
                                + resultMsg
                );
            }

            String totalCountText = getValue(
                    document.getDocumentElement(),
                    "totalCount"
            );

            // 응답에 totalCount가 없다면 임의로 추정하지 않음
            Integer totalCount = totalCountText == null
                    ? null
                    : Integer.valueOf(totalCountText);

            NodeList items =
                    document.getElementsByTagName("item");

            List<Announcement> announcements =
                    new ArrayList<>();

            for (int i = 0; i < items.getLength(); i++) {

                Element item = (Element) items.item(i);

                String etnBidNo =
                        getValue(item, "etnBidNo");

                if (etnBidNo == null) {
                    throw new IllegalStateException(
                            "공고번호 누락: item index=" + i
                    );
                }

                String priceText =
                        getValue(item, "bgngPrc");

                BigDecimal bgngPrc = priceText == null
                        ? null
                        : new BigDecimal(priceText);

                announcements.add(new Announcement(
                        etnBidNo,
                        getValue(item, "dmdOrganNm"),
                        getValue(item, "dogAddr"),
                        bgngPrc,
                        getValue(item, "lmtCndtnCdDtl")
                ));
            }

            return new Page(
                    totalCount,
                    List.copyOf(announcements)
            );

        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "입찰공고 XML 파싱 실패",
                    e
            );
        }
    }

    private static String getValue(
            Element parent,
            String tagName
    ) {
        NodeList nodes =
                parent.getElementsByTagName(tagName);

        if (nodes.getLength() == 0) {
            return null;
        }

        String value =
                nodes.item(0).getTextContent().trim();

        return value.isEmpty() ? null : value;
    }
}
