package org.example.algorithm;

import org.example.exec.ExecutionStrategy;

public interface PolynomialMultiplication {
    int[] multiply(int[] a, int[] b, ExecutionStrategy strategy);
}
