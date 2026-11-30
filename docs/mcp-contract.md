# MCP Contract & Runtime Config

## Transports
| Mode | Config | Notes |
|---|---|---|
| stdio | `mcp.transport=stdio` | Default local MCP mode. `StdioMcpServer` is conditional on `mcp.stdio.enabled=true` (default). |
| http | `mcp.transport=http` | Exposes HTTP MCP endpoint. |
| both | `mcp.transport=both` | Stdio + HTTP. |

## HTTP endpoints
- `POST /mcp` — JSON-RPC request/notification. Empty body returns JSON-RPC parse error `-32700`. Notifications return `204 No Content`; `MCP-Session-Id` header is echoed when provided.
- `GET /mcp/sse` — SSE emitter for server-to-client events.
- `GET /health` — liveness (`UP`).
- `GET /health/ready` — readiness (`READY`), reports dynamic tool count and MCP protocol version `2024-11-05` from `McpRequestHandler`.
- `GET /drift` — drift report endpoint (HTTP contract surface; see controller/tests for payload details).

## Auth
- `mcp.auth.enabled=false` default for local.
- Production-like profile: `MCP_AUTH_ENABLED=true`, `MCP_AUTH_BEARER_TOKEN` env var required when enabled.
- `McpAuthFilter` applies to `/mcp/**` and returns `401 Unauthorized` on missing/invalid bearer token.
- Never commit bearer tokens.

## Profiles (local, no deployment platform assumptions)
- `application.properties` — base defaults (`mcp.transport=stdio`, auth disabled, overlap tools disabled).
- `application-default.properties` — default marker.
- `application-local.properties` — local stdio-friendly, auth disabled.
- `application-production.properties` — hardened local/isolated runtime: `mcp.transport=both`, env-driven auth/port/path. Requires `MCP_AUTH_BEARER_TOKEN` when auth enabled.

## Tool Surface / Overlap Isolation
- Total tool registrations in code: **94** distinct `McpToolsConfig.tool(...)` names.
- Default runtime (`mcp.tools.overlap.enabled=false`): **81 tools** exposed. 13 overlapping tools are registered only when `mcp.tools.overlap.enabled=true`.
- Overlap tools (opt-in): `analyze_actuator_exposure`, `analyze_api_versioning`, `analyze_backward_compat`, `analyze_code_quality`, `analyze_interceptors_filters`, `analyze_openapi`, `analyze_swagger_exposure`, `generate_openapi`, `scan_dependency_vulnerabilities`, `scan_license_compliance`, `security_deep_scan`, `security_scan`, `test_vaadin_ui`.
- Rationale: avoid duplicating Semgrep/Maven/Specmatic/Swagger/Playwright capabilities while preserving Java/Spring/Vaadin core analysis. No overlap code deleted; gated by Spring condition.

## Error contract
Tool execution errors are serialized as:
```json
{"error":{"code":"TOOL_EXECUTION_ERROR","message":"..."}}
```
Known codes: `INVALID_ARGUMENT`, `TOOL_EXECUTION_ERROR`, `SERIALIZATION_ERROR`, `COVERAGE_GATE_FAILED`, `INVALID_PROJECT`.
JSON-RPC protocol errors use standard codes (e.g. `-32700` parse error, `-32601` method not found, `-32602` invalid params for non-object `params`).

## Validation evidence (2026-11-28)
- `McpContractSmokeTest` — 4 tests, 0 failures, 0 errors (targeted run).
- MCP HTTP contract tests exist: `McpHttpControllerContractTest`, `McpHttpControllerTest`, `McpAnalysisServerHttpContractTest`. Re-run targeted class set for fresh evidence before release claims.

## Finding schema v2 (drift reports)

`DriftReport.schemaVersion` is `2.0`. Legacy 8-field drift report constructors remain for backward compatibility and normalize to schema v2.

Each finding includes additive precision fields:
- `severity` (where applicable), `confidence` (`LOW|MEDIUM|HIGH`), `ruleId`, `evidence[]`, `metadata{}`.
- OpenAPI drifts include `confidence`, `ruleId`, `evidence[]`.
- Security AuthZ drifts include `confidence`, `ruleId`, `evidence[]`.

Precision controls (`drift-inspector.yaml`):
```yaml
precision:
  minSeverity: INFO    # INFO|LOW|MEDIUM|HIGH|CRITICAL
  minConfidence: LOW   # LOW|MEDIUM|HIGH
  includeRuleIds: []   # allowlist when non-empty
  excludeRuleIds: []   # denylist
```
Default behavior is inclusive (no filtering) unless configured.
