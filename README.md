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

# Run MCP stdio server (default and supported runtime)
java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar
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
- **Transports/config:** `mcp.transport=stdio` by default; HTTP/SSE controller scaffolding exists (`/mcp`, `/mcp/sse`) but stdio is the verified Kilo startup path.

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
./mvnw -B test
# or: mvn -B test

# Package runnable jar
./mvnw -B -DskipTests package
```

Latest verified local run in this workspace (2026-11-19): **1717 tests, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESS`, `mvn -B -ntp test`). Phase A (Option A) replaced the 6 skipped legacy `VaadinViewPlaywrightTest` browser/UI cases with deterministic HTTP/MCP contract tests aligned to the analysis server (`McpAnalysisServerHttpContractTest`: `/health`, `/health/ready`, `/mcp` JSON-RPC initialize/tools-list/notifications, `/drift` contract, SSE) without browser/UI/external app prerequisites. Phase B aligned `/health/ready` metadata to report dynamic registered tool count and MCP protocol `2024-11-05` from the handler; Docker test assets were re-scoped to HTTP/MCP contract smoke. JaCoCo report generated in this run; `jacoco:check@verify-coverage` still reports pre-existing package coverage-gate violations (see `CHANGELOG.md`).

## Kilo Startup Verification (smoke test)

```bash
# Expect 2 JSON-RPC lines on stdout (initialize, tools/list), empty stderr, exit 0 on EOF
printf '%s\n' \
  '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"smoke","version":"1.0"}}}' \
  '{"jsonrpc":"2.0","method":"notifications/initialized"}' \
  '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}' \
| java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar
```

## Notes

- `target/` is build output (gitignored); rebuild jar after source changes before Kilo runs.
- `.analysis-cache/` and `.drift-cache/` are local caches (gitignored).
- Safe file handling: prefer `*.deleted` / `*.bak` / `*.disabled` markers over hard deletes per workspace policy.

## License

MIT License - see [LICENSE](LICENSE) for details.
