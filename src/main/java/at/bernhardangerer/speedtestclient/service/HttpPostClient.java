package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class HttpPostClient extends AbstractHttpClient {
    private static final String CONTENT_TYPE = "Content-Type";
    private static final String FORM_URLENCODED = "application/x-www-form-urlencoded";

    private HttpPostClient() {
    }

    public static TransferTestResult partialPostUploadData(final String urlString, final long timeoutTime, final String dataString)
            throws ServerRequestException {
        return upload(urlString, Deadline.fromEpochMillis(timeoutTime), dataString);
    }

    static TransferTestResult upload(final String urlString, final Deadline deadline, final String dataString)
            throws ServerRequestException {
        if (urlString == null || dataString == null) {
            throw new IllegalArgumentException();
        }
        final long startNanos = System.nanoTime();
        if (deadline.remainingNanos() == 0) {
            return TransferTestResult.fromTransfer(null, 0, System.nanoTime() - startNanos);
        }
        final UploadBody body = new UploadBody(dataString);
        try {
            final HttpRequest request = createRequestBuilder(URI.create(urlString))
                    .header(CONTENT_TYPE, FORM_URLENCODED)
                    .POST(body)
                    .build();
            final HttpResponse<Void> response = send(request,
                    successfulResponse(request, HttpResponse.BodyHandlers.discarding()), deadline);
            if (!"POST".equals(response.request().method()) || !body.isFullyPublished()) {
                throw new ServerRequestException("Upload completed without publishing the full POST body");
            }
            return TransferTestResult.fromTransfer(null, body.contentLength(), System.nanoTime() - startNanos);
        } catch (TimeoutException e) {
            return TransferTestResult.fromTransfer(null, 0, System.nanoTime() - startNanos);
        } catch (IllegalArgumentException e) {
            throw new ServerRequestException(e);
        }
    }

    public static String postBodyWithSharedData(final String urlString, final String encodedBody) throws ServerRequestException {
        if (urlString == null || encodedBody == null) {
            throw new IllegalArgumentException();
        }
        try {
            final HttpRequest request = createRequestBuilder(URI.create(urlString))
                    .header("Referer", "http://c.speedtest.net/flash/speedtest.swf")
                    .header(CONTENT_TYPE, FORM_URLENCODED)
                    .POST(HttpRequest.BodyPublishers.ofString(encodedBody))
                    .build();
            return send(request, successfulResponse(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)),
                    Deadline.after(REQUEST_TIMEOUT)).body();
        } catch (TimeoutException | IllegalArgumentException e) {
            throw new ServerRequestException(e);
        }
    }

    private static final class UploadBody implements HttpRequest.BodyPublisher {
        private final HttpRequest.BodyPublisher body;
        private final AtomicBoolean completed = new AtomicBoolean();

        private UploadBody(final String data) {
            body = HttpRequest.BodyPublishers.ofString(data, StandardCharsets.UTF_8);
        }

        @Override
        public long contentLength() {
            return body.contentLength();
        }

        private boolean isFullyPublished() {
            return contentLength() == 0 || completed.get();
        }

        @Override
        public void subscribe(final Flow.Subscriber<? super ByteBuffer> subscriber) {
            completed.set(false);
            body.subscribe(new CompletionSubscriber(subscriber, completed));
        }
    }

    private record CompletionSubscriber(Flow.Subscriber<? super ByteBuffer> downstream, AtomicBoolean completed)
            implements Flow.Subscriber<ByteBuffer> {
        @Override
        public void onSubscribe(final Flow.Subscription subscription) {
            downstream.onSubscribe(subscription);
        }

        @Override
        public void onNext(final ByteBuffer buffer) {
            downstream.onNext(buffer);
        }

        @Override
        public void onError(final Throwable error) {
            downstream.onError(error);
        }

        @Override
        public void onComplete() {
            completed.set(true);
            downstream.onComplete();
        }
    }
}
