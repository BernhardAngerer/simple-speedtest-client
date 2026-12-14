package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import at.bernhardangerer.speedtestclient.util.Callback;

import java.util.concurrent.Callable;

public final class DownloadTask implements Callable<TransferTestResult> {
    private final String url;
    private final Deadline deadline;
    private final Callback callback;

    public DownloadTask(final String url, final long timeoutTime, final Callback callback) {
        this(url, Deadline.fromEpochMillis(timeoutTime), callback);
    }

    DownloadTask(final String url, final Deadline deadline, final Callback callback) {
        this.url = url;
        this.deadline = deadline;
        this.callback = callback;
    }

    @Override
    public TransferTestResult call() throws ServerRequestException {
        final TransferTestResult result = HttpGetClient.download(url, deadline);
        if (result.getBytes() > 0) {
            callback.execute();
        }
        return result;
    }

}
