# MCP Events outbound review (J02/J04)

Source: https://developers.openai.com/plugins/build/mcp-events (checked 2026-12-16).
The documented event capabilities require top-level `events` discovery and
`events/list`, `events/subscribe`, `events/unsubscribe`, authenticated principal,
persistent scoped subscription storage, HTTPS callback verification and signed
delivery. The pinned go-sdk v1.7.0 and examined v1.9.1 do not expose the top-level
Events field in ServerCapabilities. Do not silently advertise an experimental
extension instead. The live server remains unchanged.

Implemented separately: metadata-only task event, stable event identifier,
Standard Webhooks HMAC, short-lived random callback challenge, strict URL/secret
validation, public-IP DNS resolution with validated-address dialing, no proxy,
no redirects, bounded response and expiry checks. Unit tests use synthetic
responses and injected DNS/dial functions; no external callbacks are made.
No actual subscription, principal authorization, persistent storage, event
registration, delivery scheduling, ChatGPT account eligibility or live
callback has been implemented/verified here. The production Android binary
does not import this review package.

A private MCP tunnel requires the owner's Platform tunnel and ChatGPT custom
MCP permissions. MCP Events is documented for eligible web/desktop cloud
tasks and dots; native Android chat triggering is not established by this
documentation. Do not promise new-chat initiation or commercial distribution
from the private tunnel. See also
https://developers.openai.com/api/docs/guides/secure-mcp-tunnels .

Verification now returns an opaque, sender-bound in-memory lease with five-minute expiry and explicit revocation; Send rejects absent, foreign, expired or revoked leases. This is intentionally a short research lease, not persistent production subscription storage. The signature test uses an independent Python hmac/sha256 fixture vector. No user secret or live callback has been used.
