package com.stay.support;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

/**
 * N개 작업을 출발 게이트로 동시에 풀어 실행하고 성공/충돌 건수를 집계하는 헬퍼.
 * startLatch로 모든 스레드를 동시에 출발시켜 경합을 결정론적으로 재현한다 (QE-1).
 */
public final class ConcurrencyTestSupport {

    private ConcurrencyTestSupport() {}

    public record Result(int success, int conflict) {}

    /** 타임아웃 안에 모든 워커가 끝났는지(completedWithin)까지 담는 변형 — 비블로킹/데드락 부재 검증용. */
    public record TimedResult(int success, int conflict, boolean completedWithin) {}

    /**
     * task를 threadCount개 동시 실행한다.
     * CONFLICT CoreException은 충돌로 집계하고, 그 외 예외는 그대로 전파한다.
     */
    public static Result runConcurrently(int threadCount, Runnable task) throws InterruptedException {
        return runConcurrently(threadCount, index -> task.run());
    }

    /** task가 워커 인덱스(0..threadCount-1)를 받는 변형 — 워커마다 고유 입력이 필요할 때 쓴다. */
    public static Result runConcurrently(int threadCount, IntConsumer task) throws InterruptedException {
        TimedResult timed = runConcurrentlyWithin(threadCount, Long.MAX_VALUE, task);
        return new Result(timed.success(), timed.conflict());
    }

    /**
     * task를 threadCount개 동시 출발시키되 timeoutMillis 안에 모두 끝나는지까지 측정하는 변형.
     * 서로 다른 작업(워커 인덱스로 분기)을 동시 진입시켜 행 단위 비블로킹을 실증할 때 쓴다 (AC-5).
     * 타임아웃 내 미완료면 completedWithin=false — 블로킹/데드락 신호.
     */
    public static TimedResult runConcurrentlyWithin(int threadCount, long timeoutMillis, IntConsumer task)
        throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();

        boolean completedWithin;
        try {
            for (int i = 0; i < threadCount; i++) {
                int index = i;
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        task.accept(index);
                        success.incrementAndGet();
                    } catch (CoreException e) {
                        if (e.getErrorType() == ErrorType.CONFLICT) {
                            conflict.incrementAndGet();
                        } else {
                            throw e;
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }
            startLatch.countDown();
            completedWithin = doneLatch.await(timeoutMillis, TimeUnit.MILLISECONDS);
        } finally {
            executor.shutdownNow();
        }

        return new TimedResult(success.get(), conflict.get(), completedWithin);
    }
}
