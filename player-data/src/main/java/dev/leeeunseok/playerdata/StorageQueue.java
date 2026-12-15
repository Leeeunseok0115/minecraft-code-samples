package dev.leeeunseok.playerdata;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * DB 작업 전용 스레드 하나. 넣은 순서대로 돌기 때문에
 * 나갈 때 넣은 저장이 재접속 때 넣은 로드보다 항상 먼저 끝난다.
 */
public final class StorageQueue {
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PlayerData-Storage");
        t.setDaemon(true);
        return t;
    });

    public <T> CompletableFuture<T> submit(Callable<T> job) {
        CompletableFuture<T> future = new CompletableFuture<>();
        executor.execute(() -> {
            try {
                future.complete(job.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future;
    }

    /** @return 시간 안에 남은 작업이 다 끝났는지 */
    public boolean shutdown(long timeoutSeconds) {
        executor.shutdown();
        try {
            return executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
