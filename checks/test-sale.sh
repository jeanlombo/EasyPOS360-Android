#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" app/src/main/java/com/acg/easypos360/SaleBasket.java checks/SaleBasketTest.java
java -cp "$tmp" com.acg.easypos360.SaleBasketTest
