package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

public final class HttpGetClient extends AbstractHttpClient {
    private static final String INVALID_URL_STRING = "Invalid URL String";

    private HttpGetClient() {
    }

    public static TransferTestResult partialGetDownloadData(final String urlString, final long timeoutTime) throws ServerRequestException {
        return download(urlString, Deadline.fromEpochMillis(timeoutTime));
    }

    static TransferTestResult download(final String urlString, final Deadline deadline) throws ServerRequestException {
        if (urlString == null) {
            throw new IllegalArgumentException(INVALID_URL_STRING);
        }
        final long startNanos = System.nanoTime();
        final DownloadSubscriber subscriber = new DownloadSubscriber(deadline);
        try {
            final HttpRequest request = createRequestBuilder(URI.create(urlString)).GET().build();
            send(request, successfulResponse(request, HttpResponse.BodyHandlers.fromSubscriber(subscriber)), deadline);
        } catch (TimeoutException e) {
            // Keep bytes read from a successful response before the measurement window closed.
        } catch (IllegalArgumentException e) {
            throw new ServerRequestException(e);
        }
        return TransferTestResult.fromTransfer(null, subscriber.bytes.get(), System.nanoTime() - startNanos);
    }

    public static byte[] get(final String urlString) throws ServerRequestException {
        return get(urlString, Deadline.after(REQUEST_TIMEOUT));
    }

    static byte[] get(final String urlString, final Deadline deadline) throws ServerRequestException {
        if (urlString == null) {
            throw new IllegalArgumentException(INVALID_URL_STRING);
        }
        try {
            final HttpRequest request = createRequestBuilder(URI.create(urlString)).GET().build();
            return send(request, successfulResponse(request, HttpResponse.BodyHandlers.ofByteArray()), deadline).body();
        } catch (TimeoutException | IllegalArgumentException e) {
            throw new ServerRequestException(e);
        }
    }

    private static final class DownloadSubscriber implements Flow.Subscriber<List<ByteBuffer>> {
        private final Deadline deadline;
        private final AtomicLong bytes = new AtomicLong();

        private DownloadSubscriber(final Deadline deadline) {
            this.deadline = deadline;
        }

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {
            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final List<ByteBuffer> buffers) {
            if (deadline.remainingNanos() > 0) {
                bytes.addAndGet(buffers.stream().mapToLong(ByteBuffer::remaining).sum());
            }
        }

        @Override
        public void onError(final Throwable error) {
            // The body handler propagates the error to the request.
        }

        @Override
        public void onComplete() {
            // The request only needs the accumulated byte count.
        }
    }
}
