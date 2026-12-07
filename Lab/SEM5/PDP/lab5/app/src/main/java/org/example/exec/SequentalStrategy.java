package org.example.exec;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

public class SequentalStrategy implements ExecutionStrategy {

    @Override
    public <T> Future<T> exec(Callable<T> task) {
        try {
            return CompletableFuture.completedFuture(task.call());
        } catch (Exception e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public boolean isParallel() {
        return false;
    }

    @Override
    public void shutdown() {}
}
