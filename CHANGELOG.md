# Changelog

All notable changes to this project will be documented in this file.

## [1.0.0] - 2026-11-07

### Added
- **Backend Analysis**: Controllers, Services, Entities, DTOs, Enums via JavaParser + SymbolSolver
- **Vaadin Analysis**: Views, Components, Binders, Grids, Navigation via JavaParser
- **Drift Detection**: Orphaned bindings, Missing UI features, Structural issues
- **Incremental Analysis**: MapDB cache with SHA-256 content hash + mtime
- **MapDB Cache**: ACID transactions, MVCC, automatic compaction, corruption fallback
- **Capability Map**: C4 diagrams via Mermaid (draw.io compatible)
- **Security Intent Analysis**: 8 categories (Authorization, CSRF, CORS, SQLi, Data Exposure, Auth, Encryption, Deserialization)
- **SemgrepSecurityRunner**: CI integration with fail-on-CRITICAL, FAIL_ON_HIGH env var
- **Data Flow Analysis**: N+1 detection, @Transactional verification, Lazy loading detection
- **User Flow Analysis**: RouterLink, Anchor, Button navigation graphs via Mermaid
- **CLI**: Picocli with --incremental, --capability-map, --security-scan, --user-flow, -o json|text|mermaid
- **Configuration**: drift-inspector.yaml with exclusions, severity levels, annotation filtering
- **Fat JAR**: maven-shade-plugin for standalone execution
- **ConfigLoader**: YAML/JSON config with defaults

### Testing
- 104 tests passing (24 generics, 5 user flow, 4 benchmarks, 6 security, 3 capability, 5 incremental, 9 hardening, 5 dataflow, 6 security CI, 13 drift, 9 edge case, 3 integration, 2 CLI, 5 vaadin)
- 20+ generics test cases (SymbolSolver)
- 500-file benchmark (<2GB RAM, <60s)
- 9 incremental hardening tests (rename/delete/modify, corruption recovery, concurrent access)

### Fixed
- MapDB 3.x JAVA serializer compatibility
- Corrupted database graceful fallback
- File rename/delete/modify cache invalidation
- Cross-platform path normalization (forward slashes)
- Concurrent modification handling

## [Unreleased]

### Added
- **Spring AI MCP server over stdio** — 26 tools (`analyze_drift`, `analyze_drift_incremental`, `generate_capability_map`, `security_scan`, `analyze_navigation`, `analyze_dataflow`, `analyze_openapi`, `analyze_openapi_drift`, `analyze_backend`, `analyze_vaadin_full`, `analyze_user_flow`, `generate_json_report`, `analyze_platform`, `build_project`, `test_project`, `collect_coverage`, `trace_runtime`, `trace_runtime_jar`, `test_vaadin_ui`, `verify_cross_tier`, `detect_dead_code`, `analyze_archunit` + category variants)
- **StdioMcpServer** — stdio JSON-RPC MCP server (banner disabled, console logging routed to stderr, stdout carries only JSON-RPC)
- **drift-inspector.yaml wiring** — optional `configFile` parameter on all 14 analysis MCP tools
- **Version alignment** — Spring Boot 3.5.16, Jackson 2.19.2, Spring AI MCP 1.0.8, JUnit Platform 1.12.2
- **Verify gates** — OWASP dependency-check 9.0.6 and PITest 1.30.0 re-added to pom.xml
- **Benchmark Analysis** — `JProfilerBenchmarkRunner` for JProfiler-compatible performance benchmarking
- **Compliance Reporting** — `ComplianceReporter` for SOC2 / ISO 27001 audit evidence
- **Test Generation** — `TestGeneratorCLI` + `TestTemplateEngine` for template-based test generation
- **Runtime Tracing** — `TracingAgent` + `TracingRunner` for Java agent-based method call tracing
- **UI Testing** — `VaadinUITester` for Playwright smoke tests against Vaadin views
- **Cross-tier Verification** — `CrossTierVerifier` for backend endpoint ↔ Vaadin view mapping
- **Dead Code Detection** — `DeadCodeDetector` for JaCoCo coverage-based dead code analysis
- **AST Analysis** — `AstAnalyzer` for JavaParser AST traversal
- **ArchUnit** — Architecture governance rules (architecture, security, repository, transaction categories)
- **OpenAPI** — `OpenApiAnalyzer`, `OpenApiDriftAnalyzer`, `OpenApiValidator` for spec analysis and drift
- **Backend Model** — `BackendAnalyzer`, `BackendModel`, endpoints, services, repositories, entities, DTOs, enums
- **Platform Analysis** — `PlatformAnalyzer`, `ProjectBuilder`, `TargetProject`, `BuildResult`
- **Taint Tracking** — `TaintTracker`, `TaintSource`, `TaintSink`, `TaintPath` for security taint analysis
- **Transactional Boundary** — `TransactionalBoundaryAnalyzer` for @Transactional enforcement
- **Data Flow** — `DataFlowAnalyzer`, `DataFlowReport` for N+1, @Transactional, lazy loading detection
- **SpEL Resolution** — `SpelResolver` for SpEL expression security analysis
- **Repository Query** — `RepositoryQueryDeriver` for repository query optimization analysis
- **UI Components** — `VaadinComponent`, `VaadinModel`, `GridUsage`, `BinderUsage`, `NavigationItem`
- **User Flow** — `UserFlowAnalyzer`, `UserFlowReport` for RouterLink/Anchor/Button navigation graphs
- **Security** — `SecurityIntentAnalyzer`, `SecurityIntentReport`, `SecretsScanner`, `SecurityAuthzDriftAnalyzer`
- **Model** — `BackendFeature`, `FrontendElement`, `MissingUiFeature`, `OrphanedBinding`, `StructuralIssue`, `OpenApiSpec`, `VaadinModel`, `NavigationReport`, `UserFlowReport`, `CapabilityMapReport`
- **Verification** — `CrossTierVerifier`, `DeadCodeDetector`, `DeadLine`, `DeadMethod`, `DeadClass`, `DeadCodeReport`

### Testing
- 1548 tests passing (unit, integration, smoke, coverage, property-based)
- JaCoCo coverage: 94% line / 89% branch overall
- 20+ generics test cases (SymbolSolver)
- 500-file benchmark (<2GB RAM, <60s)
- 9 incremental hardening tests (rename/delete/modify, corruption recovery, concurrent access)

### Fixed
- MapDB 3.x JAVA serializer compatibility
- Corrupted database graceful fallback
- File rename/delete/modify cache invalidation
- Cross-platform path normalization (forward slashes)
- Concurrent modification handling
- DeadCodeDetectorTest API mismatch (analyze() signature, record accessors)
- TestGeneratorCLITest template placeholder values (basePath, fields, constructors, gettersSetters)
- Duplicate maven-shade-plugin declaration merged into single plugin with two executions

### Planned
- GitHub Actions CI workflow
- Maven Central publishing
- Multi-module Gradle support
- Flyway/Liquibase schema drift detection
- Parallel file walking for large codebases
- HTML report output
