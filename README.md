# Backend Drift & Cleanup Inspector

> **MCP Tool** — Detects frontend-backend synchronization drift by treating the Backend as the absolute Source of Truth.

## 🚀 Demo
Run locally with Docker:
```bash
docker compose run --rm backend-drift-inspector \
  --frontend-path=/app/data/frontend \
  --backend-spec=/app/data/backend/openapi.yaml \
  --output=/app/reports/drift-report.json
```

## 🛠️ Tech Stack
- **Language**: Java 17
- **Build**: Maven 3.9+
- **AST Analysis**: JavaParser 3.25
- **Spec Parsing**: Swagger Parser 2.1
- **CLI**: Picocli 4.7
- **JSON**: Jackson 2.17
- **Container**: Docker (Alpine Linux)

## ⚙️ Installation

### Option 1: Docker (Recommended)
```bash
git clone <repo-url>
cd backend-mcp
docker compose build
```

### Option 2: Local Maven Build
```bash
git clone <repo-url>
cd backend-mcp
mvn package -DskipTests
java -jar target/backend-drift-inspector-1.0.0-SNAPSHOT.jar --help
```

## 📦 Usage

### CLI Arguments
| Argument | Required | Description |
|----------|----------|-------------|
| `--frontend-path` | Yes | Path to frontend codebase (JS/TS/Java/Vue/Svelte) |
| `--backend-spec` | Yes | Path to OpenAPI/Swagger YAML/JSON spec |
| `--output` | No | Output JSON report path (default: `drift-report.json`) |
| `-v, --verbose` | No | Enable verbose logging |

### Example
```bash
# Local JAR
java -jar target/backend-drift-inspector-1.0.0-SNAPSHOT.jar \
  --frontend-path=../my-frontend \
  --backend-spec=../my-backend/openapi.yaml \
  --output=drift-report.json \
  -v

# Docker
docker compose run --rm backend-drift-inspector \
  --frontend-path=/app/data/frontend \
  --backend-spec=/app/data/backend/openapi.yaml \
  --output=/app/reports/drift-report.json
```

## 📊 Output Report

The tool generates a JSON report with three sections:

```json
{
  "frontendElementsToDelete": [
    {
      "filePath": "src/components/UserDashboard.tsx",
      "elementType": "API_CALL",
      "elementName": "fetch",
      "referencedBackendEndpoint": "/api/v1/users/legacy",
      "reason": "Backend endpoint no longer exists or has changed",
      "severity": "HIGH"
    }
  ],
  "newBackendFeaturesRequiringUI": [
    {
      "endpoint": "/api/v2/reports/analytics",
      "method": "GET",
      "description": "Get analytics dashboard data",
      "parameters": ["startDate:string", "endDate:string"],
      "businessLogicReference": "AnalyticsController#getDashboard",
      "priority": "HIGH"
    }
  ],
  "structuralIssues": [
    {
      "filePath": "multiple files",
      "issueType": "DUPLICATE_API_CALLS",
      "description": "Endpoint '/api/users' called from 5 locations",
      "suggestion": "Consider centralizing API calls in a service layer",
      "severity": "MEDIUM"
    }
  ],
  "summary": {
    "totalFrontendElementsToDelete": 3,
    "totalNewBackendFeatures": 7,
    "totalStructuralIssues": 2,
    "scanTimestamp": "2026-11-06T08:30:00Z"
  }
}
```

### Report Sections

1. **frontendElementsToDelete** — Orphaned frontend code referencing removed/changed backend endpoints
2. **newBackendFeaturesRequiringUI** — Backend endpoints with no frontend representation (build checklist)
3. **structuralIssues** — Code health issues (duplicates, dead code, unused exports)

## 🔑 Environment Variables
None required. All configuration via CLI arguments.

## 🧪 Testing
```bash
mvn test
```

## 📁 Project Structure
```
backend-mcp/
├── src/main/java/com/backendmcp/
│   ├── cli/           # CLI entry point (Picocli)
│   ├── model/         # Data models (records + enums)
│   ├── analysis/      # AST analysis (JavaParser + regex)
│   ├── spec/          # OpenAPI/Swagger parsing
│   ├── drift/         # Drift detection engine
│   └── report/        # JSON report generation
├── pom.xml
├── Dockerfile
├── docker-compose.yml
└── README.md
```

## 🤝 Contributing
1. Fork & create feature branch (`feat/your-feature`)
2. Commit with Conventional Commits (`feat: add xyz`)
3. Open PR against `develop`

## 📄 License
MIT
