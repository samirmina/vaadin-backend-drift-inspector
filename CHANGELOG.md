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
- **Pipeline Analysis** — `PipelineAnalyzer` + `PipelineAnalysisResult` for JavaParser-based pipeline stage and dependency analysis (`analyze_pipeline` MCP tool)
- **Performance Analysis** — `PerformanceAnalyzer` + `PerformanceProfile` + `PerformanceIssue` for N+1 query, sync-in-async, blocking-in-reactive detection (`analyze_performance` MCP tool)
- **Security Deep Scan** — `SecretsScanner` + `SecurityDeepScanAnalyzer` + `SecurityDeepScanReport` for hardcoded secrets, insecure random, path traversal, XXE, SSRF detection (`security_deep_scan` MCP tool)
- **Config Validation** — `validate_config` MCP tool for YAML/JSON drift-inspector.yaml validation
- **Cache Management** — `cache_stats` and `cache_clear` MCP tools for incremental MapDB cache operations
- **Code Generation** — `generate_controller`, `generate_entity`, `generate_openapi` MCP tools for cross-tier code generation
- **Benchmark Analysis** — `benchmark_analysis` MCP tool for analyzer performance benchmarking
- **drift-inspector.yaml wiring** — optional `configFile` parameter on all 14 analysis MCP tools

### Testing
- 1668 tests passing (unit, integration, smoke, coverage, property-based)
- JaCoCo coverage: 94% line / 89% branch overall
- New test coverage for `SecretsScanner`, `SecurityDeepScanAnalyzer`, `PipelineAnalyzer`, `PerformanceAnalyzer`

### Planned
- GitHub Actions CI workflow
- Maven Central publishing
- Multi-module Gradle support
- Flyway/Liquibase schema drift detection
- Parallel file walking for large codebases
- HTML report output
