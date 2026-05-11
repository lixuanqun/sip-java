package com.sip.gb28181;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tiny element-and-text XML builder tuned for the patterns GB28181 uses.
 *
 * <p>GB28181 MANSCDP bodies are flat element trees with no attributes,
 * no namespaces, and CDATA-free text. A hand-rolled builder is faster
 * and less error-prone than dragging in JAXB just for this.</p>
 *
 * <pre>{@code
 *   String xml = GbXmlBuilder.envelope("Query")
 *       .text("CmdType", "Catalog")
 *       .text("SN", "1")
 *       .text("DeviceID", "34020000001320000001")
 *       .build();
 * }</pre>
 *
 * <p>Output is always declared as UTF-8 and ends with a single newline.</p>
 */
public final class GbXmlBuilder {

    private final String rootElement;
    private final Map<String, String> children = new LinkedHashMap<>();

    private GbXmlBuilder(String rootElement) {
        this.rootElement = rootElement;
    }

    public static GbXmlBuilder envelope(String rootElement) {
        return new GbXmlBuilder(rootElement);
    }

    public GbXmlBuilder text(String element, String value) {
        children.put(element, value == null ? "" : value);
        return this;
    }

    public String build() {
        StringBuilder sb = new StringBuilder(256);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append('<').append(rootElement).append(">\n");
        for (var e : children.entrySet()) {
            sb.append("  <").append(e.getKey()).append('>')
                    .append(escape(e.getValue()))
                    .append("</").append(e.getKey()).append(">\n");
        }
        sb.append("</").append(rootElement).append(">\n");
        return sb.toString();
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '&' -> sb.append("&amp;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&apos;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
