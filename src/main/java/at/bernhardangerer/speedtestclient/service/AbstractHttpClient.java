package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.ServerRequestException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public abstract class AbstractHttpClient {
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final int SUCCESS_MIN = 200;
    private static final int SUCCESS_MAX = 299;
    private static final String DEADLINE_EXCEEDED = "Request deadline exceeded for ";

    protected static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .version(HttpClient.Version.HTTP_1_1)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    static HttpRequest.Builder createRequestBuilder(final URI uri) {
        if (uri != null) {
            return HttpRequest.newBuilder(uri)
                    .header("User-Agent", USER_AGENT)
                    .header("Cache-Control", "no-cache");
        } else {
            throw new IllegalArgumentException();
        }
    }

    static <T> HttpResponse.BodyHandler<T> successfulResponse(final HttpRequest request, final HttpResponse.BodyHandler<T> handler) {
        return info -> {
            final int status = info.statusCode();
            if (status < SUCCESS_MIN || status > SUCCESS_MAX) {
                throw new UncheckedIOException(new IOException("HTTP " + status + " for " + request.method() + " " + request.uri()));
            }
            return handler.apply(info);
        };
    }

    static <T> HttpResponse<T> send(final HttpRequest request, final HttpResponse.BodyHandler<T> handler, final Deadline deadline)
            throws ServerRequestException, TimeoutException {
        if (Thread.currentThread().isInterrupted()) {
            throw new ServerRequestException(new InterruptedException("Interrupted before sending " + request.uri()));
        }
        if (deadline.remainingNanos() == 0) {
            throw new TimeoutException(DEADLINE_EXCEEDED + request.uri());
        }
        final CompletableFuture<HttpResponse<T>> response = HTTP_CLIENT.sendAsync(request, handler);
        try {
            return response.get(deadline.remainingNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            response.cancel(true);
            throw new TimeoutException(DEADLINE_EXCEEDED + request.uri());
        } catch (InterruptedException e) {
            response.cancel(true);
            Thread.currentThread().interrupt();
            throw new ServerRequestException(e);
        } catch (ExecutionException e) {
            throw new ServerRequestException(e.getCause() instanceof Exception cause ? cause : e);
        }
    }
}
