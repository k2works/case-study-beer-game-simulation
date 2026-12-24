#!/usr/bin/env bash
# 行カバレッジのゲート（team の「行 80%」。案 C）。scoverage は文と分岐しか出さないので、
# XML の文の行番号から行率を算出する（tools/line-coverage）。しきい値を割ると失敗する。
# 使い方: ./scripts/coverage.sh [全体のしきい値（%）。既定 80] [プロジェクト=しきい値…]（例: domain=95）
set -euo pipefail
cd "$(dirname "$0")/.."

threshold="${1:-80}"
# テストの出力は長いので通常は捨てるが、失敗したときは原因が CI のログに残るように、失敗の行と末尾を出す。
log="$(mktemp)"
if ! sbt -batch clean coverage test coverageAggregate >"$log" 2>&1; then
  echo "NG: テストが失敗した（失敗の行と、出力の末尾 200 行）" >&2
  grep -E '\[error\]|==> X|Failed:' "$log" >&2 || true
  tail -n 200 "$log" >&2
  exit 1
fi
xml="target/scala-3.7.4/scoverage-report/scoverage.xml"
[ -f "$xml" ] || { echo "NG: $xml が無い" >&2; exit 1; }
sbt -batch "coverageTool/run $PWD/$xml $threshold ${*:2}"
