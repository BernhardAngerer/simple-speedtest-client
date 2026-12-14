package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.MissingResultException;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public abstract class AbstractTransferService {

    private static final double BITS_PER_BYTE = 8.0;
    private static final double NANOS_PER_MICROSECOND = 1_000.0;

    public static TransferTestResult testTransfer(final List<Callable<TransferTestResult>> callables, final int threads)
            throws InterruptedException, MissingResultException {
        return testTransfer(callables, threads, Deadline.after(Duration.ofNanos(Long.MAX_VALUE)));
    }

    static TransferTestResult testTransfer(final List<Callable<TransferTestResult>> callables, final int threads, final Deadline deadline)
            throws InterruptedException, MissingResultException {
        if (callables == null || callables.isEmpty() || threads <= 0) {
            throw new IllegalArgumentException();
        }
        final ExecutorService executor = Executors.newFixedThreadPool(Math.min(threads, callables.size()));
        try {
            final List<Future<TransferTestResult>> futures = executor.invokeAll(callables);
            final long durationInNanos = Math.min(deadline.elapsedNanos(), deadline.timeoutNanos());
            long bytes = 0;
            for (Future<TransferTestResult> future : futures) {
                final TransferTestResult result = future.get();
                if (result != null) {
                    bytes = Math.addExact(bytes, result.getBytes());
                }
            }
            if (bytes <= 0 || durationInNanos <= 0) {
                throw new MissingResultException("No bytes transferred during the measurement");
            }
            final double rateInMbps = bytes * BITS_PER_BYTE * NANOS_PER_MICROSECOND / durationInNanos;
            return TransferTestResult.fromTransfer(rateInMbps, bytes, durationInNanos);
        } catch (ExecutionException e) {
            throw new IllegalStateException(e.getCause());
        } finally {
            executor.shutdownNow();
        }
    }
}
