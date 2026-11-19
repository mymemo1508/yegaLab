package com.yegalab.neat.parser;

import java.io.IOException;
import java.io.StringReader;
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

    public ParsedPage parse(String rawXml) {
        if (rawXml == null || rawXml.isBlank()) {
            throw new IllegalArgumentException("XML 응답이 비어 있습니다.");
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
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);

            var builder = factory.newDocumentBuilder();
            var document = builder.parse(
                    new InputSource(new StringReader(rawXml))
            );

            Element root = document.getDocumentElement();

            String resultCode = requiredText(root, "resultCode");

            if (!"00".equals(resultCode)) {
                throw new IllegalArgumentException(
                        "NeaT API가 정상 응답하지 않았습니다. 코드: "
                                + resultCode
                );
            }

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

        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new IllegalArgumentException(
                    "NeaT XML 응답을 읽을 수 없습니다.",
                    e
            );
        }
    }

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