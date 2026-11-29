# Security / Secrets Operations

## Secrets
- Never commit secrets. Use environment variables.
- `mcp.auth.bearer-token` in `application-production.properties` reads `MCP_AUTH_BEARER_TOKEN`.
- Local profile keeps auth disabled by default for stdio local use.
- `McpAuthFilter` protects `/mcp/**` when `mcp.auth.enabled=true`; requests require `Authorization: Bearer <token>`.

## Secret scanning
- Gitleaks config: `.gitleaks.toml` (extends defaults, allows `src/test/**`, `target/**`, `*.deleted*`; allowlists MCP auth key names only).
- Recommended local command:
  ```bash
  gitleaks detect --source . --config .gitleaks.toml --no-banner
  ```
- CI: `.github/workflows/ci.yml` runs `gitleaks/gitleaks-action@v2` with `GITLEAKS_CONFIG=.gitleaks.toml`.

## Dependency scanning (OWASP Dependency-Check)
- Maven plugin configured in `pom.xml` (`org.owasp:dependency-check-maven:9.0.6`, verify phase, `failBuildOnCVSS>=7`, `autoUpdate=false`, suppression file `dependency-check-suppression.xml`).
- NVD updates can fail in restricted environments (prior observed 403/NoDataException; a rerun timed out at 120000ms in constrained environment). For reproducible runs:
  - set `NVD_API_KEY` in CI secrets and pass `-DnvdApiKey=$NVD_API_KEY` (or configure plugin `nvdApiKey`);
  - cache dependency-check data dir (for example `~/.m2/repository/org/owasp/dependency-check-data` or a dedicated `dataDirectory`);
  - keep `dependency-check-suppression.xml` reviewed and minimal.
- Do not weaken CVSS threshold.
- **Status (2026-11-28): Not measured in this environment.** Re-run in CI/networked environment with NVD API key before claiming clean/dirty dependency posture.

## Static/runtime notes
- MCP stdio reserves stdout for JSON-RPC protocol. `StdioMcpServer` protocol writes to stdout are required; non-protocol diagnostics should use SLF4J/stderr.
- Review quarantined/generated artifacts before reintroducing them into source roots.
