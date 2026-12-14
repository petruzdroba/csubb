#!/usr/bin/env bash

set -euo pipefail

BINARY="./polynomial-mpi.exe"
OUTPUT="benchmark_results.md"

MPI_PROCESSES="${MPI_PROCESSES:-4}"
REPETITIONS="${REPETITIONS:-5}"

SIZES=(16 32 64 128 256 512 1024 2048 4096)
ALGORITHMS=("regular" "karatsuba" "regular-mpi" "karatsuba-mpi")

if [[ ! -x "$BINARY" ]]; then
    echo "Error: $BINARY not found or not executable."
    echo "Compile the project first."
    exit 1
fi

if ! command -v mpirun &>/dev/null; then
    echo "Error: mpirun not found."
    exit 1
fi

run_benchmark() {
    local algorithm="$1"
    local size="$2"
    local output
    local elapsed

    if [[ "$algorithm" == *-mpi ]]; then
        output=$(mpirun --oversubscribe -np "$MPI_PROCESSES" \
            "$BINARY" "$algorithm" "$size" 2>&1) || {
            echo "Benchmark failed: $algorithm, size $size" >&2
            echo "$output" >&2
            return 1
        }
    else
        output=$("$BINARY" "$algorithm" "$size" 2>&1) || {
            echo "Benchmark failed: $algorithm, size $size" >&2
            echo "$output" >&2
            return 1
        }
    fi

    elapsed=$(sed -nE \
        's/.*Execution time: ([0-9]+([.][0-9]+)?) ms.*/\1/p' \
        <<< "$output" | tail -n 1)

    if [[ -z "$elapsed" ]]; then
        echo "Could not extract execution time:"
        echo "$output"
        return 1
    fi

    echo "$elapsed"
}

calculate_average() {
    awk '{ sum += $1; count++ } END {
        if (count > 0)
            printf "%.6f", sum / count
        else
            print "N/A"
    }'
}

echo "# Polynomial Multiplication Benchmark" > "$OUTPUT"
echo "" >> "$OUTPUT"
echo "- MPI processes: $MPI_PROCESSES" >> "$OUTPUT"
echo "- Repetitions per algorithm: $REPETITIONS" >> "$OUTPUT"
echo "- MPI algorithms use Open MPI." >> "$OUTPUT"
echo "" >> "$OUTPUT"

echo "| Polynomial size | Regular (ms) | Karatsuba (ms) | Regular MPI (ms) | Karatsuba MPI (ms) |" >> "$OUTPUT"
echo "|---:|---:|---:|---:|---:|" >> "$OUTPUT"

for size in "${SIZES[@]}"; do
    echo "Benchmarking polynomial size: $size"

    results=()

    for algorithm in "${ALGORITHMS[@]}"; do
        echo "  $algorithm"

        times=()

        for ((i = 1; i <= REPETITIONS; i++)); do
            elapsed=$(run_benchmark "$algorithm" "$size")
            times+=("$elapsed")
        done

        average=$(printf '%s\n' "${times[@]}" | calculate_average)
        results+=("$average")
    done

    printf '| %d | %s | %s | %s | %s |\n' \
        "$size" \
        "${results[0]}" \
        "${results[1]}" \
        "${results[2]}" \
        "${results[3]}" >> "$OUTPUT"
done

echo ""
echo "Benchmark completed."
echo "Results saved to: $OUTPUT"
