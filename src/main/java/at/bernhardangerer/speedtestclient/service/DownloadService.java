package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.MissingResultException;
import at.bernhardangerer.speedtestclient.model.DownloadSetting;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import at.bernhardangerer.speedtestclient.util.Callback;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

public final class DownloadService extends AbstractTransferService {
    private static final int[] SIZES = new int[]{350, 500, 750, 1000, 1500, 2000, 2500, 3000, 3500, 4000};

    public static TransferTestResult testDownload(final String serverUrl, final DownloadSetting settings, final Callback callback)
            throws InterruptedException, MissingResultException {
        if (serverUrl != null && settings != null && callback != null && settings.getTestLength() > 0) {
            final List<String> urls = generateUrls(serverUrl, settings.getThreadsPerUrl());
            final Deadline deadline = Deadline.after(Duration.ofSeconds(settings.getTestLength()));
            final List<Callable<TransferTestResult>> callables = new ArrayList<>();
            for (String url : urls) {
                callables.add(new DownloadTask(url, deadline, callback));
            }
            return testTransfer(callables, settings.getThreadsPerUrl() * 2, deadline);
        } else {
            throw new IllegalArgumentException();
        }
    }

    static List<String> generateUrls(final String serverUrl, final int threadsPerUrl) {
        if (serverUrl != null && threadsPerUrl > 0) {
            final URI directory = ServerProbeUrl.directory(serverUrl);
            final List<String> urls = new ArrayList<>();
            for (int size : SIZES) {
                final String probeUrl = directory.resolve("random" + size + "x" + size + ".jpg").toString();
                for (int iter = 0; iter < threadsPerUrl; iter++) {
                    urls.add(probeUrl);
                }
            }
            return urls;
        } else {
            throw new IllegalArgumentException();
        }
    }
}
