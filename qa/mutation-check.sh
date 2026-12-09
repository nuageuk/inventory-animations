#!/usr/bin/env bash
# Breaks each production safeguard in turn and checks that the test suite notices. See qa/mutation_check.py for what it does and its options.
set -u
cd "$(dirname "$0")/.."
exec python qa/mutation_check.py "$@"
