# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Initial implementation of Vaadin Backend Drift Inspector
- Backend analyzer for Spring Boot controllers, services, entities, DTOs, enums
- Vaadin analyzer for @Route views, Binder, Grid, components, navigation
- Drift detection engine with three core functionalities:
  - Orphaned Vaadin bindings detection (BINDER, GRID)
  - Missing UI for backend features (SERVICE_METHOD, CONTROLLER_ENDPOINT, ENTITY_FIELD)
  - Structural issues detection (DUPLICATE_ROUTE, EMPTY_BINDER, EMPTY_GRID)
- Configuration file support (drift-inspector.yaml) with:
  - Path/method/field exclusion patterns
  - Severity overrides
  - Output configuration
  - Annotation-based filtering (@NeedsVaadinView)
- CLI with options: --backend-path, --vaadin-path, --config, --output, --verbose
- Config template generation (--init-config)
- JSON report output with severity levels
- Multi-stage Docker build
- GitHub Actions CI/CD pipeline
- Maven Central publishing setup

### Changed
- N/A

### Fixed
- N/A

### Removed
- N/A

## [1.0.0] - 2026-11-06

### Added
- Initial production-ready release

---

## Version History

| Version | Date | Notes |
|---------|------|-------|
| 1.0.0   | 2026-11-06 | Initial release |
