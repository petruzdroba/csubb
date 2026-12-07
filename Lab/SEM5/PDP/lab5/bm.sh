#!/bin/bash

OUTPUT="benchmark.txt"

SIZES=(100 250 500 1000 2000 3000 5000 7500 10000 15000 20000)
METHODS=(regular karatsuba)
STRATEGIES=(sequential parallel)

echo -e "N\tM\tMethod\tStrategy\tTime(ms)" > "$OUTPUT"

for size in "${SIZES[@]}"; do
    for method in "${METHODS[@]}"; do
        for strategy in "${STRATEGIES[@]}"; do
            echo "N=$size M=$size | $method | $strategy"

            result=$(gradle benchmark \
                -PN="$size" \
                -PM="$size" \
                -Pmul_method="$method" \
                -Pexec_strategy="$strategy" \
                --quiet 2>&1)

            time=$(echo "$result" | grep -E '^[0-9]+\.[0-9]+$' | tail -n 1)

            if [[ -z "$time" ]]; then
                echo "ERROR: Could not obtain execution time."
                echo "$result"
                exit 1
            fi

            echo -e "$size\t$size\t$method\t$strategy\t$time" >> "$OUTPUT"
        done
    done
done

echo "Results saved to $OUTPUT"
