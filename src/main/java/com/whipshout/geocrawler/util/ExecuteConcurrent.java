package com.whipshout.geocrawler.util;

import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.function.Function;
import java.util.stream.Gatherer;

class ExecuteConcurrent<T, R> {
    private int taskCount;
    private final int maxConcurrency;
    private final Function<T, R> function;
    private final ExecutorService executorService;
    private final ExecutorCompletionService<R> completionService;

    ExecuteConcurrent(ExecutorService executorService, Function<T, R> function, int maxConcurrency) {
        this.function = function;
        this.executorService = executorService;
        this.completionService = new ExecutorCompletionService<>(executorService);
        this.maxConcurrency = maxConcurrency;
    }

    boolean integrate(T element, Gatherer.Downstream<? super R> downstream) {
        this.completionService.submit(() -> function.apply(element));
        taskCount++;
        if (taskCount < maxConcurrency) {
            return true;
        }
        taskCount--;
        return downstream.push(this.takeNextCompletedResult());
    }

    void finish(Gatherer.Downstream<? super R> downstream) {
        var shouldContinue = !downstream.isRejecting();
        for (int i = 0; i < taskCount && shouldContinue; i++) {
            shouldContinue = downstream.push(this.takeNextCompletedResult());
        }
        this.executorService.shutdownNow();
    }

    private R takeNextCompletedResult() {
        try {
            return this.completionService.take().get();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
