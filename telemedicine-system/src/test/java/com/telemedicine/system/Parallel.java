package com.telemedicine.system;

import com.telemedicine.system.exception.BusinessException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Запускает действия одновременно, чтобы проверить защиту от гонок. */
final class Parallel {

    private Parallel() {
    }

    /** Сколько действий удалось. Отказ по бизнес-правилу допустим, любая другая ошибка роняет тест. */
    static int countSuccessful(List<Runnable> actions) throws Exception {
        CountDownLatch start = new CountDownLatch(actions.size());
        List<Callable<Boolean>> tasks = actions.stream().<Callable<Boolean>>map(action -> () -> {
            start.countDown();
            start.await();
            try {
                action.run();
                return true;
            } catch (BusinessException e) {
                return false;
            }
        }).toList();
        ExecutorService pool = Executors.newFixedThreadPool(actions.size());
        try {
            int successful = 0;
            for (Future<Boolean> result : pool.invokeAll(tasks, 20, TimeUnit.SECONDS)) {
                successful += result.get() ? 1 : 0;
            }
            return successful;
        } finally {
            pool.shutdownNow();
        }
    }
}
