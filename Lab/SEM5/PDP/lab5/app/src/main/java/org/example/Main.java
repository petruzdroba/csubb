
package org.example;

import org.example.algorithm.*;
import org.example.exec.*;

import java.util.Arrays;
import java.util.Random;

public class Main {

    private static final int DEFAULT_N = 1000;
    private static final int DEFAULT_M = 1000;

    public static void main(String[] args) {
        int n = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_N;
        int m = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_M;

        Random random = new Random(12345);

        int[] a = new int[n];
        int[] b = new int[m];

        for (int i = 0; i < n; i++) {
            a[i] = random.nextInt(100);
        }

        for (int i = 0; i < m; i++) {
            b[i] = random.nextInt(100);
        }

        PolynomialMultiplication multiplication =
                args.length > 2 && args[2].equals("regular")
                        ? new RegularMultiplication()
                        : new KaratsubaMultiplication();

        ExecutionStrategy strategy =
                args.length > 3 && args[3].equals("sequential")
                        ? new SequentalStrategy()
                        : new ParallelStrategy(
                                Runtime.getRuntime().availableProcessors()
                        );

        long start = System.nanoTime();

        int[] result = multiplication.multiply(a, b, strategy);

        long end = System.nanoTime();

        System.out.printf("%.6f%n", (end - start) / 1_000_000.0);

        strategy.shutdown();
    }
}
