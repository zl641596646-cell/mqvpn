# AI-Native Android Network Engine

## Product direction

Build mqvpn as an independently maintained Android VPN product. Do not replace the product with a rebranded third-party client. Reuse protocol implementations and cryptographic primitives only where they are standards-based, audited, and license-compatible.

The product goal is a simple Chinese-first Android phone and Android TV client that can select, establish, observe, and recover secure network paths with minimal user input. Public/free endpoints are opportunistic and must never be represented as guaranteed service.

## Architectural decision

Use a three-plane design:

1. **Data plane (native, deterministic):** Android VpnService/TUN integration, the existing libmqvpn multipath QUIC + MASQUE CONNECT-IP core, packet forwarding, congestion control, path lifecycle, and cryptography. No LLM, remote AI call, or unpredictable policy is allowed in packet processing.
2. **Control plane (on-device, deterministic):** Kotlin service and native bridge. Owns permission flow, network callbacks, endpoint/profile lifecycle, health probes, connection state, retries, and safe policy application.
3. **Intelligence plane (advisory):** A small explainable scoring and diagnosis engine. It consumes measured RTT, loss, jitter, throughput, validation state, network type, battery/thermal constraints, and recent failures. It proposes bounded policy changes; the control plane validates them against hard safety limits before applying. Optional future model-assisted diagnosis must be offline-capable or opt-in, privacy-preserving, and never required to connect.

## Existing mqvpn foundation

The repository already contains a native multipath QUIC VPN core, MASQUE CONNECT-IP, Android SDK modules, mobile reactor code, and path scheduling. Preserve protocol compliance and existing ABI/config/control API compatibility. Do not create a second tunnel stack or replace the existing scheduler without measurements proving a benefit.

The current repository's server/client model still requires a compatible remote mqvpn server. A public VPN endpoint directory (for example, OpenVPN profiles) is not automatically compatible with this protocol. Endpoint discovery and protocol compatibility must be separate concepts.

## Android module boundaries

- `VpnServiceAdapter`: Android VPN permission, foreground service, TUN descriptor ownership, protect/bind sockets, lifecycle.
- `NetworkPathMonitor`: ConnectivityManager callbacks and per-network capabilities; no assumptions that Wi-Fi and cellular are simultaneously available.
- `NativeTunnelBridge`: narrow JNI/SDK interface to libmqvpn; explicit start/stop/add/remove path and structured events.
- `EndpointCatalog`: source adapters, provenance, protocol type, expiry, terms, and user-visible trust status.
- `EndpointValidator`: protocol-aware validation; DNS/TCP reachability alone is not a successful VPN handshake.
- `PathTelemetry`: bounded, privacy-safe rolling metrics.
- `AdaptivePolicyEngine`: deterministic score, hysteresis, cooldown, and bounded failover decisions.
- `ConnectionOrchestrator`: serializes state transitions and retries; prevents concurrent starts and stale callbacks.
- `ChinesePhoneTvUI`: accessible touch and D-pad interaction, clear connection states, and diagnostics.

## Adaptive policy v1

Start with a transparent weighted score, not machine learning:

- Reject endpoints that fail protocol, certificate, authentication, expiry, or policy checks.
- Rank validated paths using smoothed RTT, packet loss, jitter, measured throughput, and recent handshake success.
- Use hysteresis and minimum dwell time to avoid flapping.
- Prefer continuity over a small speed gain; fail over only after defined health thresholds.
- Never claim end-to-end availability based only on a ping.
- Keep user override and a safe manual disconnect.
- Record a concise reason for every automatic decision.

Weights and thresholds must be configuration-driven and tested against recorded traces. Any future learned policy must beat the deterministic baseline in reproducible tests and remain bounded by the same safety rules.

## Security and privacy requirements

- Use standard, maintained cryptographic implementations; do not invent encryption, key exchange, or certificate validation.
- Never silently trust arbitrary downloaded profiles or disable TLS/certificate checks.
- Treat public free endpoints as untrusted; show provenance and last validation time.
- Do not log payloads, credentials, private keys, or full browsing destinations.
- Store secrets using Android Keystore-backed protection where applicable.
- Provide explicit consent and clear status for Android's system VPN disclosure.
- AI diagnostics operate on minimized telemetry and never upload it without opt-in.

## Delivery sequence and acceptance gates

1. **Baseline audit:** map Android SDK modules, JNI, current VPN service, native build variants, and existing tests. Produce a working reproducible baseline build.
2. **Connection correctness:** verify VpnService TUN lifecycle, native engine startup/shutdown, DNS handling, IPv4/IPv6 routing, network handover, and leak behavior with a controlled compatible server.
3. **Deterministic intelligence v1:** implement telemetry, scoring, hysteresis, cooldown, failover, and unit tests using synthetic and recorded traces.
4. **Endpoint sources:** add only protocol-compatible sources; validate a complete handshake before advertising an endpoint as usable. Do not conflate OpenVPN profiles with mqvpn server configurations.
5. **Phone/TV UX:** Chinese-first screens, accessibility, D-pad focus, remote-control navigation, and truthful connection diagnostics.
6. **Release hardening:** repeatable CI builds, ABI/package verification, dependency/license inventory, crash tests, battery tests, and real-device end-to-end tests.

A release is not complete merely because Gradle succeeds. Acceptance requires a verified APK, checksum, install/launch test, successful tunnel handshake, and traffic/DNS/leak tests on a real Android device. TV support requires a separate D-pad test.

## Non-goals

- No AI-generated proprietary VPN protocol.
- No claims of free, unlimited, or universally reachable service.
- No fake "connected" state based on UI state or ping-only checks.
- No third-party full-client rebranding as a substitute for mqvpn product development.
