package org.example.algorithm;

import org.example.exec.ExecutionStrategy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;

public class RegularMultiplication implements PolynomialMultiplication {

    @Override
    public int[] multiply(int[] a, int[] b, ExecutionStrategy strategy) {
        if (a.length == 0 || b.length == 0) {
            return new int[0];
        }

        int[] result = new int[a.length + b.length - 1];
        int taskCount = Runtime.getRuntime().availableProcessors();
        // use ceil 10 / 3 = 4 here
        int chunkSize = (result.length + taskCount - 1) / taskCount;

        List<Future<Void>> futures = new ArrayList<>();

        for (int start = 0; start < result.length; start += chunkSize) {
            int from = start;
            // last chunk might go beyond the reuslt size
            int to = Math.min(start + chunkSize, result.length);

            futures.add(strategy.exec(() -> { // Callable
                for (int k = from; k < to; k++) {
                    for (int i = 0; i < a.length; i++) {
                        int j = k - i;

                        if (j >= 0 && j < b.length) {
                            result[k] += a[i] * b[j];
                        }
                    }
                }
                return null; // -> callable<void>
            }));
        }

        for (Future<Void> future : futures) {
            try {
                future.get();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        return result;
    }
}
