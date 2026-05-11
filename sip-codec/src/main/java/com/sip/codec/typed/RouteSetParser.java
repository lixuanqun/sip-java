package com.sip.codec.typed;

import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;
import com.sip.message.header.RawHeader;
import com.sip.message.header.typed.NameAddr;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses Route (RFC 3261 §20.34) and Record-Route (§20.30) header lists.
 *
 * <p>Both headers carry a comma-separated list of {@code name-addr}s.
 * Multiple header lines are equivalent to a single header line with the
 * values concatenated by commas, in order.</p>
 */
public final class RouteSetParser {

    private RouteSetParser() { }

    /** Parse the Route header set, preserving wire order. */
    public static List<NameAddr> route(Headers headers) {
        return collect(headers, HeaderName.ROUTE);
    }

    /** Parse the Record-Route header set, preserving wire order. */
    public static List<NameAddr> recordRoute(Headers headers) {
        return collect(headers, HeaderName.RECORD_ROUTE);
    }

    private static List<NameAddr> collect(Headers headers, HeaderName name) {
        List<NameAddr> out = new ArrayList<>();
        for (RawHeader raw : headers.all(name)) {
            out.addAll(NameAddrParser.parseList(raw.value()));
        }
        return out;
    }
}
