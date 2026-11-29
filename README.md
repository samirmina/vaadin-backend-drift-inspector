# Vaadin Backend Drift Inspector

**Java MCP server** to detect drift between Spring Boot backends and Vaadin views.

## Current Runtime (aligned)

- **Primary mode:** MCP stdio JSON-RPC server (stdout = protocol only, logging/banner suppressed).
- **Entry point:** `com.backendmcp.Main` → `McpServerApplication` (manual stdio handler; Spring AI MCP auto-config excluded for SDK compatibility).
- **Build target:** shaded executable JAR `target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar` (Java 17 target; built/tested in this environment with JDK 21).

```bash
# Build (from project root)
./mvnw -B -DskipTests package
# or: mvn -B -DskipTests package

# Run MCP stdio server (default local runtime)
java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar

# Local profile
java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar --spring.profiles.active=local

# Hardened local/isolated HTTP+stdio profile (no deployment platform assumptions)
MCP_AUTH_ENABLED=true MCP_AUTH_BEARER_TOKEN=change-me \
  java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar --spring.profiles.active=production
```

## MCP Integration (stdio)

Configure an MCP client (e.g. Kilo / Claude Desktop style stdio config):

```json
{
  "mcpServers": {
    "backend-mcp": {
      "command": "java",
      "args": ["-jar", "/absolute/path/to/backend-mcp/target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar"]
    }
  }
}
```

### Capabilities (as registered in code)
- **Tools:** 94 `ToolCallback` tool beans in `src/main/java/com/backendmcp/mcp` (94 distinct tool names registered via `tool(...)`/definitions), covering drift, Vaadin/backend analysis, security, architecture, dataflow, OpenAPI, pipelines, dependencies, generation, verification, platform/build/test, cache/config/trace, and related analysis domains.
- **Resources:** template resources for drift/security/openapi/navigation/user-flow/capability/dataflow/project/module views (`mcp/resources/ResourcesConfig`).
- **Prompts:** `analyze-drift`, `security-review`, `openapi-drift-review`, `architecture-review`, `dead-code-scan` (`mcp/prompts/PromptsConfig`).
- **Transports/config:** `mcp.transport=stdio` by default; HTTP/SSE endpoints exist (`/mcp`, `/mcp/sse`). See `docs/mcp-contract.md` and `docs/security-operations.md`.

> **Note:** Previous README revisions described a picocli `--cli` mode and CLI flags; that interface is **not implemented/wired** in the current runtime. Use MCP tools/resources/prompts over stdio for analysis workflows.

## Configuration

`drift-inspector.yaml` (project root) controls exclusions, severities, output, and annotation settings (see `src/main/java/com/backendmcp/config/*`).

## Project Structure (high level)

- `src/main/java/com/backendmcp/` — analyzers, drift/security/dataflow/openapi/vaadin/platform/mcp/etc. (251 main Java files).
- `src/main/java/com/backendmcp/mcp/` — `Main`, `McpServerApplication`, `StdioMcpServer`, `McpRequestHandler`, tool/resource/prompt configs, optional HTTP transport/auth scaffolding.
- `src/test/` — unit/integration/smoke/property tests and fixtures.

## Build & Test

```bash
# Compile + tests
./mvnw -B -ntp test

# Package runnable jar
./mvnw -B -ntp -DskipTests package

# Targeted MCP contract smoke (fast validation)
./mvnw -B -ntp -Dtest='McpContractSmokeTest' test
```

**Verified evidence (2026-11-28, this workspace):**
- `./mvnw -q -DskipTests compile` — PASS.
- `McpContractSmokeTest` — 4 tests, 0 failures, 0 errors.
- Existing `target/surefire-reports` snapshot in workspace (not rerun this turn): **394 report files, 2986 tests, 0 failures, 0 errors, 0 skipped**. Treat as historical workspace evidence; rerun `mvn -B -ntp test` for a fresh full-suite claim.
- JaCoCo XML report currently present but empty (`target/site/jacoco/jacoco.xml`, 0 bytes) — **Not measured**. Do not cite coverage percentages until regenerated from a real test+report run.
- MCP tool registration count: **94** distinct `McpToolsConfig.tool(...)` names in `src/main/java/com/backendmcp/mcp` (code-verified 2026-11-28).

## Kilo Startup Verification (smoke test)

```bash
# Expect 2 JSON-RPC lines on stdout (initialize, tools/list), empty stderr, exit 0 on EOF
printf '%s\n' \
  '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"smoke","version":"1.0"}}}' \
  '{"jsonrpc":"2.0","method":"notifications/initialized"}' \
  '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}' \
| java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar
```

## Documentation

- `docs/mcp-contract.md` — transport/auth/profile/error contract
- `docs/security-operations.md` — secrets, gitleaks, OWASP reproducibility
- `docs/pit-comparable-evidence.md` — mutation evidence protocol

## Notes

- `target/` is build output (gitignored); rebuild jar after source changes before Kilo runs.
- `.analysis-cache/` and `.drift-cache/` are local caches (gitignored).
- Safe file handling: prefer `*.deleted` / `*.bak` / `*.disabled` markers over hard deletes per workspace policy.

## License

MIT License - see [LICENSE](LICENSE) for details.
