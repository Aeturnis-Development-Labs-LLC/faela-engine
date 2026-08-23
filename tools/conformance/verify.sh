#!/usr/bin/env bash
# The ADR-0004 Invariant 8c gate: drive the conformance world (compose.conformance.yaml) over the engine's
# REST API and prove that a world the engine has never heard of — installed purely through the world-loading
# contract — is playable: look / move / say / inventory (get, drop) / emote / Behavior dispatch.
#
#   docker compose -f compose.conformance.yaml up -d --build
#   tools/conformance/verify.sh            # BASE / ACTOR / PASSWORD overridable via env
#   docker compose -f compose.conformance.yaml down -v
#
# The playable actor is REGISTERED through the engine (POST /game/{name}); the world package ships no
# credentials. Exit code 0 = every check passed; any failure prints "::error::" (GitHub-annotation style) and
# exits 1. Only curl, grep and awk are used so the same script runs locally and in CI.
set -euo pipefail

BASE="${BASE:-http://localhost:8082}"
ACTOR="${ACTOR:-Probe}"
PASSWORD="${PASSWORD:-probe-secret-1}"
GAME="$BASE/faela-game/resources/game/$ACTOR"
JAR="$(mktemp)"
trap 'rm -f "$JAR"' EXIT

fail() { echo "::error::$*"; exit 1; }
pass() { echo "  ok   $*"; }

# --- 1. the engine is up and the CONFORMANCE world is READY ---------------------------------------------
echo "Waiting for the engine on $BASE ..."
status=""
for i in $(seq 1 60); do
  status=$(curl -s "$BASE/faela-game/resources/public/worldstatus" || true)
  if echo "$status" | grep -q '"engineState":"READY"'; then echo "  engine answering after ~$((i*5))s"; break; fi
  sleep 5
done
echo "  worldstatus: $status"
echo "$status" | grep -q '"worldState":"READY"'      || fail "worldState is not READY"
echo "$status" | grep -q '"worldId":"conformance"'   || fail "the installed world is not 'conformance'"
pass "engine READY, world READY, worldId=conformance"

# --- 2. register the playable actor through the engine (no credentials in the package) ------------------
code=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$GAME" -H 'Content-Type: application/json' \
  -d "{\"name\":\"$ACTOR\",\"password\":\"$PASSWORD\",\"password2\":\"$PASSWORD\",\"sex\":\"other\",\"race\":\"human\",\"age\":\"young\",\"height\":\"average\",\"title\":\"the conformance probe\",\"realname\":\"Conformance probe\",\"email\":\"probe@example.invalid\"}")
[ "$code" = "200" ] || [ "$code" = "400" ] || fail "registration of $ACTOR returned HTTP $code"
pass "actor $ACTOR registered (HTTP $code; 400 = already exists from a previous run)"

# --- 3. authenticate (website war issues the remember-me + XSRF cookies), then logon + enter -------------
curl -s -o /dev/null -c "$JAR" -u "$ACTOR:$PASSWORD" "$BASE/"
XSRF=$(awk '$6=="XSRF-TOKEN"{print $7}' "$JAR")
[ -n "$XSRF" ] || fail "login did not issue an XSRF-TOKEN cookie (registration-based login failed?)"
play() { curl -s -b "$JAR" -H "X-XSRF-TOKEN: $XSRF" -X POST -H 'Content-Type: text/plain' --data "$1" "$GAME/play"; }
code=$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -H "X-XSRF-TOKEN: $XSRF" -X PUT "$GAME/logon")
[ "$code" = "204" ] || fail "logon returned HTTP $code"
code=$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -H "X-XSRF-TOKEN: $XSRF" -X POST "$GAME/enter")
[ "$code" = "200" ] || fail "enter returned HTTP $code"
pass "logon + enter"
# The conformance world declares no boards: the logon-news endpoint must render an empty board, not 500 (2c.4).
code=$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -H "X-XSRF-TOKEN: $XSRF" "$GAME/logonmessage")
[ "$code" = "200" ] || fail "logonmessage returned HTTP $code for a world with no news board"
pass "logon news tolerates a world without a news board"

# --- 4. look: the spawn room is the loaded hall, and the loaded item lies in it --------------------------
out=$(play "look")
echo "$out" | grep -q '"title":"Conformance Hall"' || fail "look did not show Conformance Hall: $out"
echo "$out" | grep -q '"name":"key"'               || fail "the brass key is not in the hall: $out"
pass "look (spawn room + loaded item visible)"

# --- 5. inventory: get the loaded item, see it carried, drop it again -----------------------------------
out=$(play "get key");        echo "$out" | grep -qi 'key' || fail "get key: $out"
out=$(play "inventory");      echo "$out" | grep -qi 'key' || fail "inventory does not list the key: $out"
out=$(play "look");           echo "$out" | grep -q '"name":"key"' && fail "key still in the room after get: $out"
out=$(play "drop key");       echo "$out" | grep -qi 'key' || fail "drop key: $out"
out=$(play "look");           echo "$out" | grep -q '"name":"key"' || fail "key not back in the room after drop: $out"
pass "get / inventory / drop"

# --- 6. move north over the loaded exit; the loaded NPC is there; move back ----------------------------
out=$(play "north")
echo "$out" | grep -q '"title":"Conformance Annex"' || fail "north did not reach the annex: $out"
echo "$out" | grep -q '"name":"Custodian"'           || fail "the Custodian NPC is not in the annex: $out"
out=$(play "south")
echo "$out" | grep -q '"title":"Conformance Hall"'   || fail "south did not return to the hall: $out"
pass "move (north/south over slug-resolved exits) + NPC visible"

# --- 7. say + emote (loaded vocabulary) -----------------------------------------------------------------
code=$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -H "X-XSRF-TOKEN: $XSRF" -X POST -H 'Content-Type: text/plain' --data "say conformance check" "$GAME/play")
[ "$code" = "200" ] || fail "say returned HTTP $code"
code=$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -H "X-XSRF-TOKEN: $XSRF" -X POST -H 'Content-Type: text/plain' --data "wave politely" "$GAME/play")
[ "$code" = "200" ] || fail "wave (loaded emote + adverb) returned HTTP $code"
log=$(curl -s -b "$JAR" -H "X-XSRF-TOKEN: $XSRF" "$GAME/log?offset=0")
echo "$log" | grep -qi 'conformance check' || fail "the say did not reach the actor's log: $log"
echo "$log" | grep -qi 'wave'              || fail "the wave emote did not reach the actor's log: $log"
pass "say + emote"

# --- 8. Behavior dispatch: the loaded v2 Behavior answers its loaded command ---------------------------
out=$(play "pull lever")
echo "$out" | grep -q 'bell rings' || fail "the pull-lever Behavior did not run: $out"
pass "Behavior dispatch (pull lever)"

curl -s -o /dev/null -b "$JAR" -H "X-XSRF-TOKEN: $XSRF" "$GAME/quit" || true
echo "CONFORMANCE PASS (Inv. 8c): a foreign world installed through the contract is playable — look, move, say, get/drop, emote, Behavior."
