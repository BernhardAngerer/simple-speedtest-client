package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import at.bernhardangerer.speedtestclient.util.Callback;

import java.util.concurrent.Callable;

public final class UploadTask implements Callable<TransferTestResult> {
    private final String url;
    private final Deadline deadline;
    private final String dataString;
    private final Callback callback;

    public UploadTask(final String url, final long timeoutTime, final String dataString, final Callback callback) {
        this(url, Deadline.fromEpochMillis(timeoutTime), dataString, callback);
    }

    UploadTask(final String url, final Deadline deadline, final String dataString, final Callback callback) {
        this.url = url;
        this.deadline = deadline;
        this.dataString = dataString;
        this.callback = callback;
    }

    @Override
    public TransferTestResult call() throws ServerRequestException {
        final TransferTestResult result = HttpPostClient.upload(url, deadline, dataString);
        if (result.getBytes() > 0) {
            callback.execute();
        }
        return result;
    }

}
