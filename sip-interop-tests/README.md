# sip-interop-tests

End-to-end interoperability tests against real SIP implementations.
**Activated only via the `interop` Maven profile**, because the tests
require a working Docker daemon to spin up the peer SIP server.

```bash
# Default build — interop tests excluded:
mvn verify

# Run interop tests too:
mvn verify -Pinterop
```

## What's covered

| Test | Peer image | Validates |
|------|-----------|-----------|
| `KamailioRegisterInteropTest#registersWithDigestAuth` | `kamailio/kamailio-ci:5.7-alpine` | REGISTER + 401 + Digest re-authenticate + 200 |
| `KamailioRegisterInteropTest#optionsProbeReturns200` | `kamailio/kamailio-ci:5.7-alpine` | OPTIONS probe |

## Adding a peer

The pattern in `KamailioContainer` extends straightforwardly to other
peers (Asterisk, OpenSIPS, FreeSWITCH). Create a `<Name>Container`
subclass of `GenericContainer<T>` that:

1. Pins the image tag (no `:latest`).
2. Ships its config as a `Transferable` so test infra stays declarative.
3. Exposes a `waitingFor(...)` strategy that completes only when the
   peer is actually ready to accept SIP traffic.

## CI

This module is **deliberately not part of the default `verify` reactor**.
Cloud-agent CIs without Docker degrade gracefully — `mvn verify` passes.
A dedicated CI job that *has* Docker can run `mvn verify -Pinterop` to
exercise this module.
