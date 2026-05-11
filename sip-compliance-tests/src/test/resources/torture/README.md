# Torture Fixture Repository

Byte-exact SIP message fixtures consumed by the conformance harness in
`com.sip.compliance.fixture`.

## Layout

```
torture/
├── self-test/              fixtures we authored ourselves (baseline / harness sanity)
├── rfc4475/                RFC 4475 — SIP torture test messages
└── rfc5118/                RFC 5118 — IPv6 torture test messages
```

## File pairs

Every fixture is a **two-file pair**:

| File | Format | Notes |
|------|--------|-------|
| `<id>.raw` | byte-exact SIP wire format | **CRLF line endings**, no BOM, no trailing edit, treated as binary by git (`.gitattributes`) |
| `<id>.expect.properties` | JDK `java.util.Properties` | declarative parse expectation |

## `<id>.expect.properties` schema

### Verdict (required)

```properties
verdict = accept
# or:
verdict = reject
```

### When `verdict = accept`

```properties
message.type    = request          # request | response
request.method  = INVITE           # required when message.type = request
request.uri     = sip:bob@example.com
response.status = 200              # required when message.type = response
response.reason = OK
sip.version     = SIP/2.0
header.count    = 14
body.length     = 0                # optional, defaults to 0
```

### When `verdict = reject`

```properties
error.category = malformed-start-line
error.detail   = "missing SIP-Version token after Request-URI"

# Which parser phase is expected to fire. Defaults to "structural" — the
# wire-format parser itself. Use "typed-header" for fixtures that the
# structural parser tolerates but typed Via/From/To/CSeq/etc. parsers
# must reject. Use "transaction" / "dialog" for higher-layer rejections.
parser.phase   = structural
```

The `error.category` is a stable lower-kebab-case taxonomy:

| Category | Meaning |
|----------|---------|
| `malformed-start-line` | request-line or status-line doesn't match ABNF |
| `unknown-version` | SIP version other than `SIP/2.0` |
| `malformed-header` | a header line cannot be parsed |
| `bad-content-length` | `Content-Length` missing/invalid on framed transport |
| `truncated` | message ends mid-header or mid-body |
| `unsupported-uri-scheme` | Request-URI scheme not recognized |

The list grows as the parser learns to distinguish more failure modes.

## How to add a fixture

Use the `.fixture` source file workflow — never hand-edit `.raw` files
(editors strip CR characters silently and corrupt the wire format).

1. **Author a `.fixture` source file** in the appropriate subdirectory,
   following the format:

   ```
   Free-form description of what this fixture exercises and where it
   came from (RFC section, self-test rationale, ...).

   --- raw ---
   <wire bytes, using LF as line separator in this source>
   --- expect ---
   <java.util.Properties content>
   ```

   **Conventions for the `--- raw ---` section:**
   - For a message **without a body** (`Content-Length: 0`), put one blank
     line between the last header and `--- expect ---`. That blank line
     becomes the CRLFCRLF terminator on the wire.
   - For a message **with a body**, put one blank line between the last
     header and the body content, then place the body **directly above**
     `--- expect ---` (NO trailing blank line — that would add stray
     bytes beyond `Content-Length`).

2. **Run the generator** to emit `<id>.raw` + `<id>.expect.properties`:

   ```
   python3 tools/write_fixture.py path/to/<id>.fixture
   ```

   The script transcodes LF → CRLF and preserves byte exactness.

3. **Verify** with `od -c <id>.raw | tail -2` that the message ends as
   expected (CRLFCRLF for no-body; last body byte for with-body).

4. **Re-run** `mvn -pl sip-compliance-tests test`. The harness picks up
   the new fixture automatically; no Java code changes are required.

## Provenance

- **`rfc4475/`**: messages extracted verbatim from RFC 4475 §3.1 / §3.2.
  Section numbers are preserved in fixture ids (e.g. `3.1.1.1-...`) so
  fixtures map 1:1 back to the RFC.
- **`rfc5118/`**: messages from RFC 5118 (IPv6 torture tests).
- **`self-test/`**: messages we author to anchor the harness and lock down
  baseline behaviour. These are NOT taken from any RFC and may be revised.
