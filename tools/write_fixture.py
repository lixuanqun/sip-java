#!/usr/bin/env python3
"""
Tooling: write a SIP fixture .raw file with byte-exact CRLF line endings.

The repository keeps fixtures under
`sip-compliance-tests/src/test/resources/torture/`.  Editors silently strip CR
characters on save which corrupts wire-format fixtures, so we generate them
from text source files via this helper.

Each text source file has the format:

    --- raw ---
    <wire bytes — LF in source, transcoded to CRLF in output>
    --- expect ---
    <java.util.Properties content>

Splitting convention (important):

  * The marker lines themselves are NOT part of the wire bytes.
  * The `\\n` that terminates the line PRECEDING `--- expect ---` IS part
    of the wire bytes (so the last content line keeps its trailing CRLF).
  * Authors include CRLFCRLF terminators by putting a blank line BEFORE
    `--- expect ---` (for no-body messages) or by placing body content
    immediately above the marker (for with-body messages).

This script reads such a `.fixture` file and emits both `<base>.raw` (CRLF)
and `<base>.expect.properties`.

Usage:
    python3 tools/write_fixture.py path/to/source.fixture
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

RAW_DELIM = "--- raw ---"
EXPECT_DELIM = "--- expect ---"


def split(text: str) -> tuple[str, str]:
    """Split a .fixture into (raw, expect) sections.

    The split is strictly delimiter-based: ``raw`` consists of every byte
    that appears AFTER the newline terminating the ``--- raw ---`` marker
    and BEFORE the newline introducing the ``--- expect ---`` marker.
    Whitespace inside the raw section is preserved exactly. The fixture
    author controls the final CRLFCRLF (terminating empty line) explicitly
    by putting a single blank line at the end of the raw section before
    the next delimiter.
    """
    if RAW_DELIM not in text or EXPECT_DELIM not in text:
        raise SystemExit(
            f"missing section markers in source: need '{RAW_DELIM}' and '{EXPECT_DELIM}'")

    raw_marker_idx = text.index(RAW_DELIM)
    raw_start = text.index("\n", raw_marker_idx) + 1
    expect_marker_idx = text.index(EXPECT_DELIM, raw_start)
    # Find the newline that precedes the expect marker so we don't include it.
    raw_end = text.rfind("\n", raw_start, expect_marker_idx) + 1

    raw = text[raw_start:raw_end]
    expect = text[text.index("\n", expect_marker_idx) + 1:]
    return raw, expect


_HEX_SPAN = re.compile(r"<hex>([0-9A-Fa-f\s]+)</hex>")


def to_crlf(text: str) -> bytes:
    """LF → CRLF transcoding + RFC 4475 §2.2 ``<hex>`` span expansion.

    The output is a byte string. ASCII characters in ``text`` are emitted
    unchanged (with LF rewritten to CRLF for SIP line endings); every
    ``<hex>HH HH HH</hex>`` span is replaced by the literal bytes it
    encodes. Whitespace inside the span (including newlines) is ignored.
    """
    normalised = text.replace("\r\n", "\n").replace("\n", "\r\n")

    # Walk the string and emit either ASCII bytes or expanded hex spans.
    out = bytearray()
    pos = 0
    for match in _HEX_SPAN.finditer(normalised):
        out.extend(normalised[pos:match.start()].encode("ascii"))
        hex_text = "".join(match.group(1).split())
        if len(hex_text) % 2 != 0:
            raise SystemExit(
                f"<hex> span has odd number of digits: {match.group(0)!r}")
        out.extend(bytes.fromhex(hex_text))
        pos = match.end()
    out.extend(normalised[pos:].encode("ascii"))
    return bytes(out)


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        sys.stderr.write(f"usage: {argv[0]} <source.fixture>\n")
        return 2

    src = Path(argv[1])
    if not src.exists():
        sys.stderr.write(f"source not found: {src}\n")
        return 1

    raw_text, expect_text = split(src.read_text(encoding="utf-8"))
    if not src.name.endswith(".fixture"):
        raise SystemExit(f"source must end with .fixture: {src}")
    base_name = src.name[: -len(".fixture")]
    raw_path = src.with_name(base_name + ".raw")
    expect_path = src.with_name(base_name + ".expect.properties")

    raw_bytes = to_crlf(raw_text)
    raw_path.write_bytes(raw_bytes)

    expect_path.write_text(expect_text, encoding="utf-8")

    sys.stdout.write(f"wrote {raw_path} ({len(raw_bytes)} bytes, CRLF)\n")
    sys.stdout.write(f"wrote {expect_path}\n")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
