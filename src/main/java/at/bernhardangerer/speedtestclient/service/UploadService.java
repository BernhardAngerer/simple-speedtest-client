package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.MissingResultException;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import at.bernhardangerer.speedtestclient.model.UploadSetting;
import at.bernhardangerer.speedtestclient.util.Callback;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;

public final class UploadService extends AbstractTransferService {
    private static final int[] SIZES = new int[]{32768, 65536, 131072, 262144, 524288, 1048576, 7340032};
    private static final String CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String CONTENT = "content1=";

    public static TransferTestResult testUpload(final String serverUrl, final UploadSetting settings, final int threads,
                                                final Callback callback)
            throws InterruptedException, MissingResultException {
        if (serverUrl != null && settings != null && callback != null && settings.getTestLength() > 0) {
            final int[] uploadSizes = Arrays.copyOfRange(SIZES, settings.getRatio() - 1, SIZES.length);
            final int uploadCount = (int) Math.ceil((double) settings.getMaxChunkCount() / (double) uploadSizes.length);
            final List<String> payloads = new ArrayList<>();
            for (int size : uploadSizes) {
                payloads.add(generateDataString(size));
            }
            final Deadline deadline = Deadline.after(Duration.ofSeconds(settings.getTestLength()));
            final List<Callable<TransferTestResult>> callables = new ArrayList<>();
            for (String payload : payloads) {
                for (int iter = 0; iter < uploadCount; iter++) {
                    callables.add(new UploadTask(serverUrl, deadline, payload, callback));
                }
            }
            return testTransfer(callables, threads, deadline);
        } else {
            throw new IllegalArgumentException();
        }
    }

    static String generateDataString(final int size) {
        if (size > 0) {
            final int multiplier = (int) Math.ceil(size / (float) CHARS.length());
            final StringBuilder dataString = new StringBuilder(CONTENT);
            dataString.append(CHARS.repeat(Math.max(0, multiplier)));
            return dataString.substring(0, size);
        } else {
            throw new IllegalArgumentException("Invalid size");
        }
    }

}
