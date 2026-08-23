#!/usr/bin/env bash
# ADR-0003 / ADR-0004 Invariant 8a — build independence, proven — plus the ledger #4 residue watch.
#
# Two simultaneous facts, stated separately on purpose (2c.5 review):
#
#   INV. 8a — ENGINE PURITY (PURE_ENGINE_ARTIFACTS: faela-game.war, faela-app.war, our nested engine jars)
#     build from a tree with NO Tier-W roots  +  contain ZERO Tier-W markers. Absolute. Any hit = FAIL.
#
#   LEDGER #4 — PRESENTATION RESIDUE (MONITORED_PRESENTATION_ARTIFACTS: faela-web.war)
#     built and scanned exactly the same way; the Tier-W material it still carries (the Old Pages prose, their
#     reader and menu wiring, the theme CSS) is enumerated in tools/inv8a/ledger-4-residue.txt, reported on
#     every run, may only shrink, and must reach zero for the public release gate (ADR-0003 Inv. 9). A hit that
#     is NOT enumerated there = FAIL (an unexpected leak). Enumerated hits are reported as known residue —
#     never as "exemptions to 8a": the web WAR is not claimed world-pure.
#
# How: export the committed tree hermetically (git archive), REMOVE every Tier-W root
# (tools/inv8a/tier-w-roots.txt) plus, when present, the release denylist (tools/release-publish/
# public-manifest.exclude) so the build sees what the public tree sees; build all engine modules in that pruned
# tree; unzip each WAR (and our own nested jars) and grep for the markers in tools/inv8a/tier-w-markers.txt.
#
#   tools/inv8a/prove.sh                  # from the repo root; needs git, mvn, unzip, grep
#   MVN_FLAGS="-o" tools/inv8a/prove.sh   # extra Maven flags (e.g. offline locally)
#   TREE_DIR=<dir> tools/inv8a/prove.sh   # prove an ALREADY-EXPORTED tree (the release publisher's denylisted
#                                         # export): no git archive, the tree is used as-is (Tier-W roots still
#                                         # pruned defensively). PROOF_LABEL names it in the output.
#   REQUIRE_ZERO_RESIDUE=1 ...            # publication mode: known ledger-4 residue is ALSO a failure — the
#                                         # public tree must carry none (ADR-0003 Inv. 9, M11 Track A).
#
# Exit 0 = Inv. 8a holds for the pure engine artifacts AND the web residue is exactly the known set
# (and, with REQUIRE_ZERO_RESIDUE=1, that set is empty).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
HERE="$ROOT/tools/inv8a"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
TREE="$WORK/tree"
MODULES="${MODULES:-karchanentities,karchan,karchangame,karchanpersonal}"
# Classification of the artifacts the proof opens (by normalized WAR name).
PURE_ENGINE_ARTIFACTS="faela-game.war faela-app.war"
MONITORED_PRESENTATION_ARTIFACTS="faela-web.war"

fail() { echo "::error::$*"; exit 1; }
note() { echo "  $*"; }
# list files may be checked out with CRLF; strip the CR so globs and markers match exactly
lines() { tr -d '\015' < "$1" | grep -v '^[[:space:]]*#' | sed '/^[[:space:]]*$/d'; }
has() { case " $1 " in *" $2 "*) return 0 ;; *) return 1 ;; esac; }

# --- 1. the tree under proof: a hermetic export of HEAD, or an already-exported tree (TREE_DIR) -------------
cd "$ROOT"
if [ -n "${TREE_DIR:-}" ]; then
  [ -d "$TREE_DIR" ] || fail "TREE_DIR '$TREE_DIR' is not a directory"
  TREE="$(cd "$TREE_DIR" && pwd)"
  HEAD_SHA="${PROOF_LABEL:-$(basename "$TREE")}"
  echo "Inv. 8a proof + ledger #4 residue watch for exported tree '$HEAD_SHA'"
  note "using the supplied tree as-is (no git archive)"
else
  HEAD_SHA=$(git rev-parse --short HEAD)
  echo "Inv. 8a proof + ledger #4 residue watch for $HEAD_SHA"
  mkdir -p "$TREE"
  git archive HEAD | tar -x -C "$TREE"
  note "exported HEAD to a scratch tree"
fi

# --- 2. remove every Tier-W root (+ the release denylist, when present) ------------------------------------
removed=0
prune() {
  local pattern="$1" matches m
  matches=$(cd "$TREE" && compgen -G "$pattern" || true)
  for m in $matches; do
    rm -rf "$TREE/$m"; removed=$((removed+1)); note "pruned  $m"
  done
}
while IFS= read -r line; do
  prune "${line// /}"
done < <(lines "$HERE/tier-w-roots.txt")
if [ -f "$ROOT/tools/release-publish/public-manifest.exclude" ]; then
  while IFS= read -r line; do
    prune "${line// /}"
  done < <(lines "$ROOT/tools/release-publish/public-manifest.exclude")
fi
note "removed $removed Tier-W / denylisted path(s); the build below sees none of them"
for must_be_gone in world db/site docs/lore; do
  [ -e "$TREE/$must_be_gone" ] && fail "$must_be_gone survived pruning"
done

# --- 3. build every engine artifact from the pruned tree ----------------------------------------------------
note "building modules [$MODULES] with zero Tier-W input ..."
( cd "$TREE" && mvn -B -q ${MVN_FLAGS:-} -pl "$MODULES" -am package -DskipTests ) \
  || fail "the engine did not build without its Tier-W inputs (Inv. 8a violated)"
note "build OK"

# --- 4. open the artifacts and scan them for Tier-W markers ------------------------------------------------
mapfile -t MARKERS < <(lines "$HERE/tier-w-markers.txt")
mapfile -t RESIDUE < <(lines "$HERE/ledger-4-residue.txt")
is_known_residue() { # $1 = "<war name>:<path inside war>"
  local key="$1" pat
  for pat in "${RESIDUE[@]}"; do
    # shellcheck disable=SC2254
    case "$key" in $pat) return 0 ;; esac
  done
  return 1
}
leaks=0; residues=0; pure_scanned=""; monitored_scanned=""
for war in $(cd "$TREE" && ls karchan/target/*.war karchangame/target/*.war karchanpersonal/target/*.war 2>/dev/null); do
  name=$(basename "$war" .war); name="${name%-2*}.war"   # faela-game-<version>.war -> faela-game.war
  if has "$PURE_ENGINE_ARTIFACTS" "$name"; then
    kind=PURE_ENGINE; pure_scanned="$pure_scanned $name"
  elif has "$MONITORED_PRESENTATION_ARTIFACTS" "$name"; then
    kind=MONITORED_PRESENTATION; monitored_scanned="$monitored_scanned $name"
  else
    fail "unclassified artifact $name — add it to PURE_ENGINE_ARTIFACTS or MONITORED_PRESENTATION_ARTIFACTS"
  fi
  X="$WORK/x-$name"; rm -rf "$X"; mkdir -p "$X"
  unzip -q -o "$TREE/$war" -d "$X"
  # our own nested jars (entities etc.) are deflated; unzip them so their class constants are scannable
  for jar in "$X"/WEB-INF/lib/faela-*.jar; do
    [ -f "$jar" ] || continue
    J="$X/WEB-INF/lib/$(basename "$jar" .jar).unpacked"; mkdir -p "$J"; unzip -q -o "$jar" -d "$J"; rm -f "$jar"
  done
  for m in "${MARKERS[@]}"; do
    while IFS= read -r hit; do
      [ -n "$hit" ] || continue
      rel="${hit#"$X"/}"
      if [ "$kind" = MONITORED_PRESENTATION ] && is_known_residue "$name:$rel"; then
        residues=$((residues+1)); echo "  residue (ledger #4, known)  $name:$rel  <- '$m'"
      else
        # In a PURE_ENGINE artifact nothing is ever tolerated, listed or not.
        leaks=$((leaks+1)); echo "::error::unexpected Tier-W leak in $kind artifact $name:$rel  <- '$m'"
      fi
    done < <(grep -rlaF -- "$m" "$X" 2>/dev/null | grep -v '\.map$' || true)
  done
done
[ -n "$pure_scanned" ] || fail "no PURE_ENGINE artifact was scanned"
[ -n "$monitored_scanned" ] || fail "no MONITORED_PRESENTATION artifact was scanned"

echo
if [ "$leaks" -gt 0 ]; then
  fail "FAILED: $leaks unexpected Tier-W leak(s) (see above)"
fi
if [ "${REQUIRE_ZERO_RESIDUE:-0}" = "1" ] && [ "$residues" -gt 0 ]; then
  fail "FAILED (publication mode): $residues known ledger-4 residue(s) remain in the monitored presentation artifact; the public tree must carry none (ADR-0003 Inv. 9) — see tools/inv8a/ledger-4-residue.txt and M11 Track A2"
fi
echo "INV. 8a HOLDS (engine purity) for $HEAD_SHA — pure engine artifacts [${pure_scanned# }] built with no Tier-W input and contain 0 Tier-W markers."
echo "LEDGER #4 residue (monitored presentation artifacts [${monitored_scanned# }]): $residues known Tier-W residue(s), 0 unexpected — enumerated in tools/inv8a/ledger-4-residue.txt, may only shrink, must reach zero for the public release gate."
