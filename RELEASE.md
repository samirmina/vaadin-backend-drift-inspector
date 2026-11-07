# Release Process

## Prerequisites

1. GPG key configured for signing
2. Sonatype Central Publishing credentials
3. GitHub token with release permissions

## Release Steps

### 1. Prepare Release

```bash
# Update version in pom.xml (remove -SNAPSHOT)
mvn versions:set -DnewVersion=1.0.0

# Update CHANGELOG.md
# Commit changes
git add pom.xml CHANGELOG.md
git commit -m "chore: prepare release 1.0.0"
```

### 2. Create Release Tag

```bash
git tag -a v1.0.0 -m "Release 1.0.0"
git push origin v1.0.0
```

### 3. GitHub Actions will:
- Run tests
- Build and sign artifacts
- Publish to Maven Central
- Create GitHub Release with artifacts
- Push Docker image

### 4. Verify Release

```bash
# Check Maven Central
https://central.sonatype.com/artifact/com.backendmcp/vaadin-backend-drift-inspector/1.0.0

# Check Docker Hub
docker pull backendmcp/vaadin-backend-drift-inspector:1.0.0
```

## Post-Release

```bash
# Prepare next development version
mvn versions:set -DnewVersion=1.0.1-SNAPSHOT
git add pom.xml
git commit -m "chore: prepare for next development iteration"
```
