# Release Notes

## v1.0.0 - Initial Release

### 🎉 Features

#### Core Analysis
- **Backend Analysis**: Full Spring Boot analysis (controllers, services, entities, DTOs, enums) using JavaParser + SymbolSolver
- **Vaadin Analysis**: Complete Vaadin view analysis (routes, components, binders, grids, navigation)
- **Drift Detection**: Detects orphaned bindings, missing UI features, structural issues

#### Incremental Analysis
- **MapDB Cache**: Persistent caching with SHA-256 content hashes + mtime
- **ACID Transactions**: Commit/rollback support
- **MVCC Concurrency**: Multiple readers, single writer
- **Auto Compaction**: Background log-structured merge reclaims space
- **Corruption Handling**: Graceful fallback to in-memory cache

#### Capability Mapping
- **C4 Diagrams**: Mermaid output compatible with draw.io
- **4 Containers**: Web App, REST API, Service Layer, Database
- **Component Mapping**: Views, Controllers, Services, Entities
- **Relationships**: View→Controller, Controller→Service, Service→Entity

#### Security Analysis
- **8 Categories**: Authorization, CSRF, CORS, SQLi, Data Exposure, Auth, Encryption, Deserialization
- **Semgrep Integration**: 10 rule sets, CI fail on CRITICAL
- **FAIL_ON_HIGH**: Environment variable for stricter CI

#### Data Flow Analysis
- **N+1 Detection**: Multiple entities, collections without fetch joins
- **@Transactional**: State-changing endpoints without verified transactional boundaries
- **Lazy Loading**: Controller/view layer lazy collection access
- **Trace**: @RequestBody → @RestController → @Service → @Entity → @Route

#### User Flow
- **Navigation Graph**: Mermaid flowchart
- **Sources**: RouterLink, Anchor, Button, MenuBar, Tabs
- **Types**: Static (RouterLink), Dynamic (Button), Layout (addToNavbar)

#### CLI
```bash
java -jar drift-inspector.jar <backend> <vaadin> \
  --incremental --capability-map --security-scan --user-flow -o json
```

### Hardening
- 20+ generics test cases (SymbolSolver)
- 500-file benchmark: <2GB RAM, <60s
- Cache invalidation: rename/delete/modify, corruption recovery
- Semgrep CI: fail on CRITICAL
- Data flow: N+1, @Transactional, lazy loading

### Testing
- 104 tests passing
- 24 generics, 5 user flow, 4 benchmarks, 6 security, 3 capability, 5 incremental, 9 hardening, 5 dataflow, 5 security CI, 13 drift, 9 edge case, 3 integration, 2 CLI, 5 vaadin
