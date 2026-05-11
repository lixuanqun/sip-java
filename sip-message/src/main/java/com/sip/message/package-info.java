/**
 * SIP message domain types.
 *
 * <h2>Design principles</h2>
 * <ul>
 *   <li>Immutable. All types are {@code record}s or sealed value types.</li>
 *   <li>Total. Invalid combinations are unrepresentable at the type level
 *       (e.g. {@link com.sip.message.SipMessage} is a sealed hierarchy of
 *       request and response).</li>
 *   <li>Zero allocation on the hot path where possible: headers are stored
 *       as a copy-on-write list, lookups use a normalized lowercase name.</li>
 *   <li>No I/O. Parsing/encoding lives in {@code sip-codec}.</li>
 * </ul>
 */
package com.sip.message;
