package com.sip.gb28181;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Tiny XML parser tuned for GB28181 MANSCDP bodies.
 *
 * <p>Handles the limited subset GB28181 actually uses: a single root
 * element containing flat {@code <Name>text</Name>} children. No
 * attributes, no nested elements, no namespaces.</p>
 *
 * <p>For documents outside this subset (e.g. nested {@code <DeviceList>}
 * with {@code <Item>} children), use a real XML parser. The parser is
 * intentionally minimal to keep the module dependency-free.</p>
 */
public final class GbXmlParser {

    private GbXmlParser() { }

    public static Parsed parse(String xml) {
        if (xml == null) {
            throw new IllegalArgumentException("xml is null");
        }
        String s = xml.trim();
        // Strip XML declaration if present.
        if (s.startsWith("<?xml")) {
            int end = s.indexOf("?>");
            if (end < 0) {
                throw new IllegalArgumentException("unterminated XML declaration");
            }
            s = s.substring(end + 2).trim();
        }

        int rootOpen = s.indexOf('<');
        if (rootOpen < 0) {
            throw new IllegalArgumentException("no root element");
        }
        int rootOpenEnd = s.indexOf('>', rootOpen + 1);
        if (rootOpenEnd < 0) {
            throw new IllegalArgumentException("unterminated root opening tag");
        }
        String rootName = s.substring(rootOpen + 1, rootOpenEnd).trim();
        String closeTag = "</" + rootName + ">";
        int closeIdx = s.lastIndexOf(closeTag);
        if (closeIdx < 0) {
            throw new IllegalArgumentException("missing closing tag for <" + rootName + ">");
        }

        String inner = s.substring(rootOpenEnd + 1, closeIdx);
        Map<String, String> children = new LinkedHashMap<>();
        int i = 0;
        while (i < inner.length()) {
            int open = inner.indexOf('<', i);
            if (open < 0) break;
            int openEnd = inner.indexOf('>', open + 1);
            if (openEnd < 0) {
                throw new IllegalArgumentException("unterminated opening tag at offset " + open);
            }
            String tagOpen = inner.substring(open + 1, openEnd).trim();
            if (tagOpen.startsWith("/")) {
                // mismatched closer
                throw new IllegalArgumentException(
                        "unexpected closing tag: '" + tagOpen + "'");
            }
            // self-closing?
            if (tagOpen.endsWith("/")) {
                String name = tagOpen.substring(0, tagOpen.length() - 1).trim();
                children.put(name, "");
                i = openEnd + 1;
                continue;
            }
            String name = tagOpen;
            // find matching closer
            String close = "</" + name + ">";
            int cIdx = inner.indexOf(close, openEnd + 1);
            if (cIdx < 0) {
                throw new IllegalArgumentException("missing closing tag for <" + name + ">");
            }
            String value = unescape(inner.substring(openEnd + 1, cIdx));
            children.put(name, value);
            i = cIdx + close.length();
        }
        return new Parsed(rootName, children);
    }

    private static String unescape(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '&') {
                int semi = s.indexOf(';', i + 1);
                if (semi < 0) {
                    sb.append(c);
                    i++;
                    continue;
                }
                String entity = s.substring(i + 1, semi);
                switch (entity) {
                    case "lt" -> sb.append('<');
                    case "gt" -> sb.append('>');
                    case "amp" -> sb.append('&');
                    case "quot" -> sb.append('"');
                    case "apos" -> sb.append('\'');
                    default -> {
                        if (entity.startsWith("#")) {
                            try {
                                int code = entity.startsWith("#x") || entity.startsWith("#X")
                                        ? Integer.parseInt(entity.substring(2), 16)
                                        : Integer.parseInt(entity.substring(1));
                                sb.appendCodePoint(code);
                            } catch (NumberFormatException ignore) {
                                sb.append('&').append(entity).append(';');
                            }
                        } else {
                            sb.append('&').append(entity).append(';');
                        }
                    }
                }
                i = semi + 1;
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }

    /** Result of parsing a flat MANSCDP-style XML document. */
    public record Parsed(String rootElement, Map<String, String> children) {

        public Parsed {
            children = Map.copyOf(children);
        }

        public Optional<String> get(String name) {
            return Optional.ofNullable(children.get(name));
        }

        public Optional<GbCommand> command() {
            return get("CmdType").map(GbCommand::of);
        }
    }
}
