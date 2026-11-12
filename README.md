# Drift Inspector MCP Server

[![Build](https://github.com/samirmina/vaadin-backend-drift-inspector/actions/workflows/ci.yml/badge.svg)](https://github.com/samirmina/vaadin-backend-drift-inspector/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/com.backendmcp/vaadin-backend-drift-inspector.svg)](https://search.maven.org/artifact/com.backendmcp/vaadin-backend-drift-inspector)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

**Pure Java MCP server** to detect drift between Spring Boot backend and Vaadin views.

## Features

| Feature | Description | Coverage |
|---------|-------------|----------|
| **Backend Analysis** | Controllers, Services, Entities, DTOs, Enums | 84% / 68% |
| **Vaadin Analysis** | Views, Components, Binders, Grids, Navigation | 95% / 82% |
| **Drift Detection** | Orphaned bindings, Missing UI, Structural issues | 100% / 100% |
| **Incremental Analysis** | MapDB cache (SHA-256 + mtime), corruption handling | 89% / 73% |
| **Capability Map** | C4 diagrams via Mermaid for draw.io | 100% / 100% |
| **Security Intent** | 8 categories, semgrep_mcp integration | 98% / 89% |
| **Data Flow Analysis** | N+1, @Transactional, Lazy loading | 98% / 84% |
| **User Flow** | RouterLink, Anchor, Button navigation graphs (Mermaid) | 95% / 82% |
| **Configuration** | YAML/JSON with validation | 100% / 100% |
| **Report Generation** | JSON, TEXT, MERMAID output | 100% / 100% |
| **Benchmark** | JProfiler-compatible performance benchmarking | 100% / 100% |
| **Compliance** | SOC2 / ISO 27001 audit evidence reports | 95% / 85% |
| **Test Generation** | Template-based test generation (controller, service, repository, vaadin-view, dto, entity) | 100% / 100% |
| **Runtime Tracing** | Java agent-based method call tracing | 100% / 100% |
| **UI Testing** | Playwright smoke tests for Vaadin views | 100% / 100% |
| **Cross-tier Verification** | Backend endpoint ↔ Vaadin view mapping | 100% / 100% |
| **Dead Code Detection** | JaCoCo coverage-based dead code analysis | 100% / 100% |
| **AST Analysis** | JavaParser AST traversal (classes, methods, fields) | 100% / 100% |
| **ArchUnit** | Architecture governance rules | 100% / 100% |
| **OpenAPI** | OpenAPI/Swagger spec analysis and drift | 100% / 100% |

## Quick Start

```bash
# Build
./mvnw clean package -DskipTests

# Run MCP server (default mode — stdout carries ONLY JSON-RPC)
java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar

# Run picocli CLI (behind --cli flag)
java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar --cli \
  /path/to/backend /path/to/vaadin \
  --incremental --capability-map --security-scan --user-flow -o json
```

### CLI Options (`--cli` mode)

| Flag | Description |
|------|-------------|
| `--cli` | Run picocli CLI instead of MCP stdio server |
| `--incremental` | Enable MapDB cache (SHA-256 + mtime) |
| `--capability-map` | Generate C4 Mermaid diagram |
| `--security-scan` | Run 8-category security analysis |
| `--user-flow` | Generate navigation graph (Mermaid) |
| `-o json|text|mermaid` | Output format |
| `-c <config>` | Config file path (default: drift-inspector.yaml) |

## Configuration

Create `drift-inspector.yaml` in project root:

```yaml
exclude:
  paths:
    - "**/actuator/**"
    - "**/health/**"
    - "**/metrics/**"
    - "**/swagger/**"
    - "**/api-docs/**"
    - "**/h2-console/**"
  methods:
    - "count*"
    - "findById"
    - "findAll*"
    - "search"
    - "exists*"
  fields:
    - "version"
    - "createdAt"
    - "updatedAt"
    - "password"
    - "secret"
    - "token"
severity:
  ENTITY_FIELD: "MEDIUM"
  ORPHANED_BINDING: "CRITICAL"
  SERVICE_METHOD: "MEDIUM"
  CONTROLLER_ENDPOINT: "HIGH"
output:
  file: "drift-report.json"
  format: "JSON"      # JSON, TEXT, MERMAID
  prettyPrint: true
annotation:
  enabled: true
  className: "com.backendmcp.annotation.NeedsVaadinView"
```

### Configuration Options

| Section | Option | Type | Default | Description |
|---------|--------|------|---------|-------------|
| **exclude.paths** | Array of glob patterns | List<String> | See above | Paths to exclude from analysis (e.g., actuator, health endpoints) |
| **exclude.methods** | Array of method name patterns | List<String> | See above | Method names to exclude (wildcards supported, e.g., `count*`, `findById`) |
| **exclude.fields** | Array of field names | List<String> | See above | Field names to exclude from drift detection (e.g., `version`, `password`) |
| **severity.ENTITY_FIELD** | LOW \| MEDIUM \| HIGH \| CRITICAL | String | MEDIUM | Severity for entity field drift |
| **severity.ORPHANED_BINDING** | LOW \| MEDIUM \| HIGH \| CRITICAL | String | CRITICAL | Severity for orphaned Vaadin binder bindings |
| **severity.SERVICE_METHOD** | LOW \| MEDIUM \| HIGH \| CRITICAL | String | MEDIUM | Severity for service method drift |
| **severity.CONTROLLER_ENDPOINT** | LOW \| MEDIUM \| HIGH \| CRITICAL | String | HIGH | Severity for controller endpoint drift |
| **output.file** | Path string | String | drift-report.json | Output file path |
| **output.format** | JSON \| TEXT \| MERMAID | String | JSON | Output format |
| **output.prettyPrint** | true \| false | Boolean | true | Pretty-print JSON output |
| **annotation.enabled** | true \| false | Boolean | true | Enable `@NeedsVaadinView` annotation generation |
| **annotation.className** | Fully qualified class name | String | com.backendmcp.annotation.NeedsVaadinView | Annotation class to use/generate |

### Validation

Invalid configs fail fast with clear messages:
- Severity values must be one of: LOW, MEDIUM, HIGH, CRITICAL (case-insensitive)
- Output format must be one of: JSON, TEXT, MERMAID (case-insensitive)
- `annotation.className` is required when `annotation.enabled: true`

Example error:
```
Config validation failed for drift-inspector.yaml:
  - ENTITY_FIELD must be one of: [LOW, MEDIUM, HIGH, CRITICAL]
  - output.format must be one of: [JSON, TEXT, MERMAID]
```

## MCP Integration (stdio)

The project exposes a Spring AI MCP server over stdio JSON-RPC. The default entry point
(`java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar`) starts the MCP
stdout carries ONLY JSON-RPC messages as required by the MCP stdio transport; console logging
is routed to stderr and the Spring Boot banner is disabled.

**Dependencies** (already declared in `pom.xml`):
```xml
<dependency>
  <groupId>org.springframework.ai</groupId>
  <artifactId>spring-ai-starter-mcp-server</artifactId>
  <version>1.0.8</version>
</dependency>
<dependency>
  <groupId>org.springframework.ai</groupId>
  <artifactId>spring-ai-mcp</artifactId>
  <version>1.0.8</version>
</dependency>
```

**26 tools are registered** (see `McpToolsConfig`): `analyze_drift`, `analyze_drift_incremental`,
`generate_capability_map`, `security_scan`, `analyze_navigation`, `analyze_dataflow`,
`analyze_openapi`, `analyze_openapi_drift`, `analyze_backend`, `analyze_vaadin_full`,
`analyze_user_flow`, `generate_json_report`, `analyze_platform`, `build_project`,
`test_project`, `collect_coverage`, `trace_runtime`, `trace_runtime_jar`, `test_vaadin_ui`,
`verify_cross_tier`, `detect_dead_code`, `analyze_archunit` (and category variants:
`analyze_archunit_transaction`, `analyze_archunit_security`, `analyze_archunit_repository`,
`analyze_archunit_architecture`).

Configure Claude Desktop (`claude_desktop_config.json`):
```json
{
  "mcpServers": {
    "drift-inspector": {
      "command": "java",
      "args": ["-jar", "/full/path/to/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar"]
    }
  }
}
```

**CLI mode** — The picocli CLI (`--incremental`, `--capability-map`, `--security-scan`,
`--user-flow`, `-o json|text|mermaid`) is available behind the `--cli` flag:
```bash
java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar --cli \
  --incremental --capability-map --security-scan -o json \
  /path/to/backend /path/to/vaadin
```

## Architecture

```
Backend (Spring)          Vaadin (Frontend)
    │                           │
    ▼                           ▼
┌─────────┐               ┌─────────┐
│Backend  │               │ Vaadin  │
│Analyzer │               │Analyzer │
└────┬────┘               └────┬────┘
     │                         │
     └──────────┬──────────────┘
                ▼
         ┌─────────────┐
         │DriftDetector│
         └──────┬──────┘
                │
    ┌──────────┼──────────┐
    ▼          ▼          ▼
┌─────────┐ ┌─────────┐ ┌─────────┐
│Security │ │DataFlow │ │Capability│
│Intent   │ │Analyzer │ │Map      │
└─────────┘ └─────────┘ └─────────┘
                │
                ▼
         ┌─────────────┐
         │StdioMcpServer│
         │(MCP stdio)   │
         └─────────────┘
                │
    ┌──────────┼──────────┐
    ▼          ▼          ▼
MCP Client      MCP Client      MCP Client
(Claude Desktop) (IDE)       (Custom)
```

## Hardening Checklist

- ✅ SymbolSolver generics: 20+ test cases in CI
- ✅ 500-file project: <2GB RAM, <60s
- ✅ Incremental cache: invalidation tests pass
- ✅ Security rules: CI fails on CRITICAL

## Testing

```bash
# All tests (1548+ tests passing)
./mvnw test

# Specific modules
./mvnw test -Dtest=IncrementalSmokeTest,IncrementalHardeningTest
./mvnw test -Dtest=SecurityIntentSmokeTest,SemgrepCITest
./mvnw test -Dtest=DataFlowSmokeTest
./mvnw test -Dtest=CapabilityMapSmokeTest
./mvnw test -Dtest=UserFlowSmokeTest,VaadinComponentSmokeTest
```

## Coverage Status (JaCoCo)

| Package | Line Coverage | Branch Coverage | Status |
|---------|---------------|-----------------|--------|
| `com.backendmcp.model` | 100% | 100% | ✅ |
| `com.backendmcp.capability` | 100% | 100% | ✅ |
| `com.backendmcp.drift` | 100% | 100% | ✅ |
| `com.backendmcp.config` | 100% | 100% | ✅ |
| `com.backendmcp.report` | 100% | 100% | ✅ |
| `com.backendmcp.vaadin` | 95% | 82% | 🔧 In progress |
| `com.backendmcp.security` | 98% | 89% | 🔧 In progress |
| `com.backendmcp.dataflow` | 98% | 84% | 🔧 In progress |
| `com.backendmcp.backend` | 84% | 68% | ⚠️ Structural gaps |
| `com.backendmcp.incremental` | 89% | 73% | ⚠️ Structural gaps |
| `com.backendmcp.analysis` | 93% | 85% | ⚠️ Structural gaps |
| `com.backendmcp.benchmark` | 100% | 100% | ✅ |
| `com.backendmcp.compliance` | 100% | 100% | ✅ |
| `com.backendmcp.mcp` | 100% | 100% | ✅ |
| `com.backendmcp.platform` | 100% | 100% | ✅ |
| `com.backendmcp.testgen` | 100% | 100% | ✅ |
| `com.backendmcp.tracing` | 100% | 100% | ✅ |
| `com.backendmcp.ui` | 100% | 100% | ✅ |
| `com.backendmcp.verification` | 100% | 100% | ✅ |
| `com.backendmcp.archunit` | 100% | 100% | ✅ |

**Overall: 94% line / 89% branch**

Structural gaps (lambdas, `System.exit`, `IllegalAccessError`, JavaParser type solver) documented in JaCoCo reports.

## License

MIT License - see [LICENSE](LICENSE) for details.
