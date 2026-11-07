# Drift Inspector MCP Server

[![Build](https://github.com/backendmcp/vaadin-backend-drift-inspector/actions/workflows/ci.yml/badge.svg)](https://github.com/backendmcp/vaadin-backend-drift-inspector/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/com.backendmcp/vaadin-backend-drift-inspector.svg)](https://search.maven.org/artifact/com.backendmcp/vaadin-backend-drift-inspector)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

**Pure Java MCP server** to detect drift between Spring Boot backend and Vaadin views.

## Features

| Feature | Description |
|---------|-------------|
| **Backend Analysis** | Controllers, Services, Entities, DTOs, Enums |
| **Vaadin Analysis** | Views, Components, Binders, Grids, Navigation |
| **Drift Detection** | Orphaned bindings, Missing UI, Structural issues |
| **Incremental Analysis** | MapDB cache (SHA-256 + mtime), corruption handling |
| **Capability Map** | C4 diagrams via Mermaid for draw.io |
| **Security Intent** | 8 categories, semgrep_mcp integration |
| **Data Flow Analysis** | N+1, @Transactional, Lazy loading |
| **User Flow** | RouterLink, Anchor, Button navigation graphs |

## Quick Start

```bash
# Build
./mvnw clean package -DskipTests

# Run (standalone JAR)
java -jar target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar \
  /path/to/backend /path/to/vaadin \
  --incremental --capability-map --security-scan --user-flow -o json
```

### CLI Options

| Flag | Description |
|------|-------------|
| `--incremental` | Enable MapDB cache (SHA-256 + mtime) |
| `--capability-map` | Generate C4 Mermaid diagram |
| `--security-scan` | Run 8-category security analysis |
| `--user-flow` | Generate navigation graph (Mermaid) |
| `-o json\|text\|mermaid` | Output format |
| `-c <config>` | Config file path |

## Configuration

Create `drift-inspector.yaml` in project root:

```yaml
exclude:
  paths: ["**/actuator/**", "**/health/**", "**/metrics/**"]
  methods: ["count*", "findById", "findAll*"]
  fields: ["version", "createdAt", "password", "secret"]
severity:
  ORPHANED_BINDING: "CRITICAL"
  MISSING_UI: "HIGH"
  N_PLUS_ONE: "HIGH"
output:
  file: "drift-report.json"
  format: "JSON"
```

## MCP Integration (stdio)

Add to `pom.xml`:
```xml
<dependency>
  <groupId>io.modelcontextprotocol</groupId>
  <artifactId>mcp-java-server</artifactId>
  <version>0.5.0</version>
</dependency>
```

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
```

## Hardening Checklist

- ✅ SymbolSolver generics: 20+ test cases in CI
- ✅ 500-file project: <2GB RAM, <60s
- ✅ Incremental cache: invalidation tests pass
- ✅ Security rules: CI fails on CRITICAL

## Testing

```bash
# All tests
./mvnw test

# Specific modules
./mvnw test -Dtest=IncrementalSmokeTest,IncrementalHardeningTest
./mvnw test -Dtest=SecurityIntentSmokeTest,SemgrepCITest
./mvnw test -Dtest=DataFlowSmokeTest
./mvnw test -Dtest=CapabilityMapSmokeTest
./mvnw test -Dtest=UserFlowSmokeTest,VaadinComponentSmokeTest
```

## License

MIT License - see [LICENSE](LICENSE) for details.
