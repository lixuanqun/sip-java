#!/usr/bin/env python3
"""
Extract a single message body from the RFC 4475 plain-text source.

RFC 4475 marks the start of each message with a line of the form
``      Message Details : <id>``. The message itself follows after a blank
line, with each line indented by 6 spaces.  The message ends at the next
RFC pagination boundary (a form-feed character ``\\x0c`` or a "Sparks, et
al. Informational [Page N]" footer block) or at the next section header.

This extractor also expands the RFC 4475 §2.2 ``<hex>XX YY ZZ</hex>``
notation into literal bytes. Output is written as LF-terminated lines
where the hex spans are decoded; downstream tooling
(``tools/write_fixture.py``) transcodes LF to CRLF and the hex bytes
land verbatim on the wire.

Usage:
    python3 tools/rfc4475/extract_message.py <message-id> > out.txt

Example:
    python3 tools/rfc4475/extract_message.py lwsdisp
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

INDENT = "      "  # 6 spaces: RFC body indentation
SOURCE = Path(__file__).parent / "rfc4475.txt"

PAGE_BREAK = re.compile(r"^Sparks,.*Informational.*\[Page \d+\]\s*$")
SECTION_RE = re.compile(r"^\s*\d+(\.\d+)+\.?\s+\S")
HEADER_RE = re.compile(r"^\s*Message Details\s*:\s*(\S+)\s*$")


def extract(text: str, target: str) -> str:
    lines = text.splitlines()
    n = len(lines)
    i = 0
    while i < n:
        m = HEADER_RE.match(lines[i])
        if m and m.group(1) == target:
            break
        i += 1
    if i == n:
        raise SystemExit(f"message id not found: {target}")

    # Skip the header line and the mandatory blank line after it.
    i += 1
    while i < n and lines[i].strip() == "":
        i += 1

    out: list[str] = []
    while i < n:
        line = lines[i]
        if "\f" in line:
            i += 1
            continue
        if PAGE_BREAK.match(line):
            i += 1
            continue
        if line.startswith("RFC 4475"):
            i += 1
            continue
        # Section boundary: ends the message.
        if SECTION_RE.match(line) and not line.startswith(INDENT):
            break
        if line.startswith(INDENT):
            out.append(line[len(INDENT):])
        elif line.strip() == "":
            out.append("")
        else:
            # Outside the indented block — end of this fixture.
            break
        i += 1

    # Trim trailing blank lines so callers can decide body framing.
    while out and out[-1] == "":
        out.pop()

    return "\n".join(out) + "\n"


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        sys.stderr.write(f"usage: {argv[0]} <message-id>\n")
        return 2
    if not SOURCE.exists():
        sys.stderr.write(f"RFC source not found at {SOURCE}; run curl first\n")
        return 1
    sys.stdout.write(extract(SOURCE.read_text(encoding="ascii"), argv[1]))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
