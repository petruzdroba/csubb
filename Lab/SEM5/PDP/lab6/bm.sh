#!/usr/bin/env bash

set -euo pipefail

CPP="./hamiltonian"
JAVA="gradle"
JAVA_TASK="run"

THREADS=8
SEED=12345
RUNS=5

VERTICES=(10 12 14 16 18)
GRAPHS=("with" "without")

OUTPUT="benchmark.csv"

echo "language,graph,vertices,threads,mode,run,time_ms" > "$OUTPUT"

run_cpp() {
    local vertices=$1
    local graph=$2
    local mode=$3

    "$CPP" "$vertices" "$THREADS" "$graph" "$SEED" "$mode"
}

run_java() {
    local vertices=$1
    local graph=$2
    local mode=$3

    "$JAVA" -q "$JAVA_TASK" --args="$vertices $THREADS $graph $SEED $mode"
}

benchmark() {
    local language=$1
    local runner=$2

    for graph in "${GRAPHS[@]}"; do
        for vertices in "${VERTICES[@]}"; do
            for mode in seq par; do

                echo "Running $language | $graph | $vertices vertices | $mode"

                for ((run = 1; run <= RUNS; run++)); do
                    time_ms=$("$runner" "$vertices" "$graph" "$mode")

                    echo "$language,$graph,$vertices,$THREADS,$mode,$run,$time_ms" \
                        >> "$OUTPUT"
                done
            done
        done
    done
}

benchmark cpp run_cpp
benchmark java run_java

echo
echo "Benchmark complete. Results saved to $OUTPUT"
