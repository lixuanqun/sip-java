package com.sip.compliance;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Placeholder for the RFC 4475 (SIP Torture Tests) gate.
 *
 * <p>Once the parser is implemented, this class will:</p>
 * <ol>
 *   <li>Load every torture vector from {@code src/test/resources/torture/}.</li>
 *   <li>Parse each fixture and assert it either succeeds (valid messages)
 *       or fails in the expected way (intentionally malformed messages).</li>
 *   <li>Round-trip every valid fixture through encoder → parser and check
 *       structural equality.</li>
 * </ol>
 *
 * <p>RFC 5118 (IPv6 quirks) will follow the same pattern.</p>
 */
class Rfc4475TortureSmokeTest {

    @Test
    void harnessIsWiredUp() {
        // Smoke test so the compliance module isn't empty.
        assertThat(getClass().getSimpleName()).isEqualTo("Rfc4475TortureSmokeTest");
    }
}
