# RFC 4475 / RFC 5118 Torture Test Fixtures

This directory hosts the verbatim message fixtures used by the compliance harness.

## Where to get them

- **RFC 4475** — *Session Initiation Protocol (SIP) Torture Test Messages*
  <https://datatracker.ietf.org/doc/html/rfc4475>
  The RFC contains 32 message fixtures embedded inline. The de-facto canonical
  byte-exact versions live in the `sipit/torture` repositories — pick a single
  source and commit the bytes verbatim, do not normalize line endings.
- **RFC 5118** — *Session Initiation Protocol (SIP) Torture Test Messages
  for IPv6* <https://datatracker.ietf.org/doc/html/rfc5118>

## Conventions

- One file per fixture, named after the section in the RFC, e.g.
  `3.1.1.1-short-tortuous-invite.txt`.
- For each fixture, a companion `*.expect.json` file declares whether the
  parser is expected to `accept` or `reject` it, and (for accepted messages)
  the expected start-line.
- Line endings are **CRLF** as on the wire. Do not let your editor convert.
