package org.example.exec;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ParallelStrategy implements ExecutionStrategy {

    private final ExecutorService executor;

    public ParallelStrategy(int threadCount) {
        executor = Executors.newFixedThreadPool(threadCount);
    }

    @Override
    public <T> Future<T> exec(Callable<T> task) {
        return executor.submit(task);
    }

    @Override
    public boolean isParallel() {
        return true;
    }

    @Override
    public void shutdown() {
        // allows submitted tasks to finish
        executor.shutdown();
    }
}
