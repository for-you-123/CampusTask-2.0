#!/usr/bin/env bash
# Run one real MySQL integration test, with independent evidence per execution.
set -euo pipefail
cd "$(dirname "$0")/.."
case_name="${1:-twoUsersRaceForLastSlot}"
case "$case_name" in
  twoUsersRaceForLastSlot|sameUserConcurrentRequestsCannotClaimTwice|sixUsersRaceForThreeSlots|rollbackRestoresSlotAndRemovesClaim|cancelRestoresSlotAndAnotherUserCanClaim|submitRejectResubmitApprovePersistsAcrossTransactions|concurrentCancelAndSubmitHaveExactlyOneWinner|concurrentReviewsCannotBothSucceed) ;;
  *) echo "Unknown case: $case_name" >&2; exit 2 ;;
esac
: "${CAMPUS_CLAIM_TEST_USER:?Set dedicated MySQL test account}"
: "${CAMPUS_CLAIM_TEST_PASSWORD:?Set dedicated MySQL test password}"
if command -v mvn >/dev/null 2>&1; then
  maven=(mvn)
else
  maven=(bash ./mvnw)
fi
# Store logs outside target: Maven clean will not remove evidence.
mkdir -p evidence
out="$(mktemp -d "evidence/${case_name}-XXXXXXXX")"
"${maven[@]}" -v > "$out/environment.txt" 2>&1 || { cat "$out/environment.txt"; exit 2; }
if ! grep -Eq 'Java version: 17([., ]|$)' "$out/environment.txt"; then
  echo 'Use JDK 17 for comparable experiments.' >&2
  cat "$out/environment.txt" >&2
  exit 2
fi
{
  printf 'case=%s\n' "$case_name"
  printf 'started_utc=%s\n' "$(date -u +%FT%TZ)"
  uname -srmo
  if git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    git rev-parse HEAD
    git status --short
  else
    echo 'source=archive-without-git-history'
  fi
  # Source digest is useful even before the local Git history has been restored.
  find src -type f -print0 | sort -z | xargs -0 sha256sum
  sha256sum pom.xml
} >> "$out/environment.txt"
set +e
"${maven[@]}" -B -Dstyle.color=never "-Dtest=MarketClaimMySqlIT#$case_name" clean test > "$out/maven.log" 2>&1
rc=$?
set -e
printf '%s\n' "$rc" > "$out/maven-exit.txt"
if [[ -d target/surefire-reports ]]; then
  cp -a target/surefire-reports "$out/"
fi
printf 'finished_utc=%s\n' "$(date -u +%FT%TZ)" >> "$out/environment.txt"
printf 'Evidence: %s\nMaven exit code: %s\n' "$out" "$rc"
# A nonzero exit is preserved for the calling experiment harness.
exit "$rc"
