package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;
import com.sip.message.header.RawHeader;
import com.sip.message.header.typed.ContactValue;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses Contact header values (RFC 3261 §20.10):
 *
 * <pre>
 *   Contact          =  ("Contact" / "m") HCOLON
 *                       ( STAR / (contact-param *(COMMA contact-param)) )
 *   contact-param    =  (name-addr / addr-spec) *(SEMI contact-params)
 * </pre>
 *
 * <p>Returns either a single wildcard entry or a list of named contacts.</p>
 */
public final class ContactParser {

    private ContactParser() { }

    public static List<ContactValue> parseAll(Headers headers) {
        List<ContactValue> out = new ArrayList<>();
        boolean sawWildcard = false;
        for (RawHeader raw : headers.all(HeaderName.CONTACT)) {
            String v = raw.value().trim();
            if ("*".equals(v)) {
                if (!out.isEmpty()) {
                    throw new SipCodecException(
                            SipCodecException.Category.MALFORMED_HEADER, -1,
                            "Contact: '*' cannot be combined with other contact values");
                }
                sawWildcard = true;
                out.add(ContactValue.wildcard());
                continue;
            }
            if (sawWildcard) {
                throw new SipCodecException(
                        SipCodecException.Category.MALFORMED_HEADER, -1,
                        "additional Contact values after wildcard '*'");
            }
            for (var na : NameAddrParser.parseList(v)) {
                out.add(ContactValue.of(na));
            }
        }
        return out;
    }
}
