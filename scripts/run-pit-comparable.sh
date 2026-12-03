#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
OUT="${1:-target/pit-evidence/full-comparable-$(date +%Y%m%d-%H%M%S)}"
mkdir -p "$OUT"
LOG="${OUT}/pit.log"
echo "Comparable PIT run: $(date -Iseconds)" | tee "$LOG"
echo "reportsDirectory=$OUT" | tee -a "$LOG"
mvn -B -ntp -DskipTests compile test-compile | tee -a "$LOG"
mvn -B -ntp org.pitest:pitest-maven:mutationCoverage \
  -Dmutators=DEFAULTS \
  -DtimestampedReports=false \
  -DreportsDirectory="$OUT" \
  -DoutputFormats=XML,HTML \
  -DfailWhenNoMutations=true \
  | tee -a "$LOG"
RC=${PIPESTATUS[0]}
echo "EXIT:$RC" | tee -a "$LOG"
if [ -f "$OUT/mutations.xml" ]; then
  python3 - <<'PY' "$OUT/mutations.xml"
import sys,xml.etree.ElementTree as ET,collections
r=ET.parse(sys.argv[1]).getroot()
s=collections.Counter(m.get('status') for m in r.findall('mutation'))
t=sum(s.values()); k=s.get('KILLED',0)
print(f"TOTAL={t} KILLED={k} SURVIVED={s.get('SURVIVED',0)} NO_COVERAGE={s.get('NO_COVERAGE',0)} TIMED_OUT={s.get('TIMED_OUT',0)}")
print(f"KILL_PCT={k*100/t if t else 0:.2f}")
PY
fi
exit $RC
