package org.example.exec;

import java.util.concurrent.Callable;
import java.util.concurrent.Future;

public interface ExecutionStrategy {
    <T> Future<T> exec(Callable<T> task);
    boolean isParallel();
    void shutdown();
}
