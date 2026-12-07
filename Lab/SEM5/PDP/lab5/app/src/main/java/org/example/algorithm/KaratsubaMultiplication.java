package org.example.algorithm;

import org.example.exec.ExecutionStrategy;

import java.util.Arrays;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;


public class KaratsubaMultiplication implements PolynomialMultiplication {

    // degree of polynomial, under this threshold, karatsuba will use sequencial multiplication 0n^2
    private static final int THRESHOLD = 32;

    @Override
    public int[] multiply(int[] a, int[] b, ExecutionStrategy strategy) {
        if (a.length == 0 || b.length == 0) {
            return new int[0];
        }

        if (!strategy.isParallel()) {
            return karatsubaSequential(a, b);
        }

        // create a pool and run the root task in it.
        try (ForkJoinPool pool = new ForkJoinPool()) {
            return pool.invoke(new KaratsubaTask(a, b));
        }
    }

    private int[] karatsubaSequential(int[] a, int[] b) {
        if (Math.min(a.length, b.length) <= THRESHOLD) {
            return regular(a, b);
        }

        // split at the same coeff power x
        int mid = Math.max(a.length, b.length) / 2;

        // Write a(x) = a0 + a1 * x^m   and   b(x) = b0 + b1 * x^m
        int[] a0 = Arrays.copyOfRange(a, 0, Math.min(mid, a.length));
        int[] a1 = Arrays.copyOfRange(a, Math.min(mid, a.length), a.length);
        int[] b0 = Arrays.copyOfRange(b, 0, Math.min(mid, b.length));
        int[] b1 = Arrays.copyOfRange(b, Math.min(mid, b.length), b.length);

        int[] z0 = karatsubaSequential(a0, b0);                  // low  * low
        int[] z1 = karatsubaSequential(add(a0, a1), add(b0, b1)); // (a0+a1) * (b0+b1)
        int[] z2 = karatsubaSequential(a1, b1);                  // high * high

        return combine(a, b, z0, z1, z2, mid);
    }

    private class KaratsubaTask extends RecursiveTask<int[]> {
        private final int[] a, b;

        KaratsubaTask(int[] a, int[] b) {
            this.a = a;
            this.b = b;
        }

        @Override
        protected int[] compute() {
            if (Math.min(a.length, b.length) <= THRESHOLD) {
                return regular(a, b);
            }

            int mid = Math.max(a.length, b.length) / 2;

            int[] a0 = Arrays.copyOfRange(a, 0, Math.min(mid, a.length));
            int[] a1 = Arrays.copyOfRange(a, Math.min(mid, a.length), a.length);
            int[] b0 = Arrays.copyOfRange(b, 0, Math.min(mid, b.length));
            int[] b1 = Arrays.copyOfRange(b, Math.min(mid, b.length), b.length);

            KaratsubaTask z0Task = new KaratsubaTask(a0, b0);
            KaratsubaTask z1Task = new KaratsubaTask(add(a0, a1), add(b0, b1));
            KaratsubaTask z2Task = new KaratsubaTask(a1, b1);

            // start  tasks async on another thread
            z0Task.fork();
            z1Task.fork();

            // current thread computes
            int[] z2 = z2Task.compute();

            // then waits
            int[] z0 = z0Task.join();
            int[] z1 = z1Task.join();

            return combine(a, b, z0, z1, z2, mid);
        }
    }


    // On^2 mul every coefficient of a times every one of b.
    // product of a[i]*x^i and b[j]*x^j lands at position i + j.
    // Result length is (n - 1) + (m - 1) + 1 = n + m - 1.
    private int[] regular(int[] a, int[] b) {
        int[] result = new int[a.length + b.length - 1];

        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < b.length; j++) {
                result[i + j] += a[i] * b[j];
            }
        }

        return result;
    }

    private int[] add(int[] a, int[] b) {
        int[] result = new int[Math.max(a.length, b.length)];

        for (int i = 0; i < result.length; i++) {
            result[i] = (i < a.length ? a[i] : 0) + (i < b.length ? b[i] : 0);
        }

        return result;
    }

    private int[] subtract(int[] a, int[] b) {
        int[] result = Arrays.copyOf(a, Math.max(a.length, b.length)); // avoid shared mut state

        for (int i = 0; i < b.length; i++) {
            result[i] -= b[i];
        }

        return result;
    }

    /**
     * Builds the final product from the three partial results.
     *
     * Math behind it:
     *   a * b = (a0 + a1*x^m)(b0 + b1*x^m)
     *         = a0*b0 + (a0*b1 + a1*b0)*x^m + a1*b1*x^(2m)
     *         =   z0   +      middle * x^m   +   z2 * x^(2m)
     *
     * We never computed the middle term directly. We got it for free:
     *   z1 = (a0+a1)(b0+b1) = a0*b0 + a0*b1 + a1*b0 + a1*b1
     *   => middle = z1 - z0 - z2
     * This is why 3 multiplications are enough instead of 4.
     */
    private int[] combine(int[] a, int[] b, int[] z0, int[] z1, int[] z2, int m) {
        // Turn z1 into the real middle term.
        z1 = subtract(subtract(z1, z0), z2);

        int[] result = new int[a.length + b.length - 1];

        addShifted(result, z0, 0);      // z0
        addShifted(result, z1, m);      // middle * x^m
        addShifted(result, z2, 2 * m);  // z2 * x^(2m)

        return result;
    }

    // Adds 'value' into 'result', starting at index 'shift'
    // basically mutiplies with valeus of x^shift
    private void addShifted(int[] result, int[] value, int shift) {
        for (int i = 0; i < value.length && i + shift < result.length; i++) {
            result[i + shift] += value[i];
        }
    }
}