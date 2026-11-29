#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -encoding UTF-8 -d "$tmp" app/src/main/java/com/acg/easypos360/TicketFormatter.java checks/TicketFormatterTest.java
java -cp "$tmp" TicketFormatterTest
