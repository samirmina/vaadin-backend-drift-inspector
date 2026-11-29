# Comparable PIT Evidence

## Gate status (postponed, evidence-gated)
- **Comparable gate baseline:** 7997 mutants.
- **Gate target:** `>=6398` killed (80%).
- **Authoritative pre-run baseline:** `3467/7997` killed (43%); gap `2931`.
- **Latest full run (2026-11-27):** `target/pit-evidence/mutations-full-8008-20261127.xml` — `5135K/2205S/654N/14TO`, 64.12%, 8008 mutants, `RC=0`. **Invalid for gate** because mutant count is not 7997; report separately, do not use for gate claim.
- **2026-11-28 rerun attempt:** `target/pit-evidence/full-run-20261128` / `/tmp/pit-full-20281128.log` observed without `mutations.xml` (stale/unresolved). Treat as **not comparable evidence** until a complete `mutations.xml` with `RC=0` and 7997 mutants exists.

## Required for comparable full run
- `mvn org.pitest:pitest-maven:mutationCoverage` (no `-DskipTests`)
- `-Dmutators=DEFAULTS`
- `-DtimestampedReports=false`
- isolated `-DreportsDirectory=target/pit-evidence/<run-name>`
- surefire excludes unchanged (`**/integration/*Test.java`)
- `RC=0`, non-empty `mutations.xml`
- no concurrent Maven/PITest on same target
- copy evidence before next run

## Validation
- Record total mutants, killed, survived, no_coverage, timed_out, run_in_error.
- Only claim gate when total is 7997 and killed >= 6398.
- If total differs (e.g. 8008), mark run invalid for gate and report separately.
- Before any new run, confirm no active Maven/PIT process is writing the same target.

## Command
```bash
./scripts/run-pit-comparable.sh target/pit-evidence/full-comparable-YYYYMMDD
```

## Operational notes
- PIT gate remains postponed until comparable evidence reaches target or a concrete blocker is recorded.
- Do not report "gate met" from scoped runs, partial runs, or non-7997 mutant totals.
