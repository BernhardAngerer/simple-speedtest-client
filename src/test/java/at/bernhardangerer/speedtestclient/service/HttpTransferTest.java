package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.MissingResultException;
import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.model.DownloadSetting;
import at.bernhardangerer.speedtestclient.model.Server;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import at.bernhardangerer.speedtestclient.model.UploadSetting;
import at.bernhardangerer.speedtestclient.type.DistanceUnit;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(5)
class HttpTransferTest {
    private static final byte[] BODY = "local response".getBytes(StandardCharsets.UTF_8);
    private static final byte[] LATENCY_BODY = "test=test\n".getBytes(StandardCharsets.UTF_8);
    private final CountDownLatch release = new CountDownLatch(1);
    private HttpServer server;
    private String url;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        release.countDown();
        server.stop(0);
    }

    @Test
    void uploadCountsTheUtf8BodyOfAnAcceptedPost() throws ServerRequestException {
        final String payload = "content1=café";
        final byte[] expected = payload.getBytes(StandardCharsets.UTF_8);
        final AtomicReference<byte[]> received = new AtomicReference<>();
        server.createContext("/", exchange -> {
            try (exchange) {
                received.set(exchange.getRequestBody().readAllBytes());
                exchange.sendResponseHeaders(204, -1);
            }
        });

        final TransferTestResult result = HttpPostClient.partialPostUploadData(url, 0, payload);

        assertArrayEquals(expected, received.get());
        assertEquals((long) expected.length, result.getBytes());
    }

    @Test
    void uploadRejectsHttpErrorsAndDroppedConnections() {
        server.createContext("/rejected", exchange -> respond(exchange, 413));
        server.createContext("/dropped", exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
            }
        });

        final var rejected = assertThrows(ServerRequestException.class,
                () -> HttpPostClient.partialPostUploadData(url + "/rejected", 0, "content1=payload"));
        assertTrue(rejected.getMessage().contains("HTTP 413"));
        assertThrows(ServerRequestException.class,
                () -> HttpPostClient.partialPostUploadData(url + "/dropped", 0, "content1=payload"));
    }

    @Test
    void uploadRejectsRedirectFromPostToGet() {
        server.createContext("/redirect", exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                exchange.getResponseHeaders().set("Location", "/success");
                exchange.sendResponseHeaders(303, -1);
            }
        });
        server.createContext("/success", exchange -> respond(exchange, 200));

        assertThrows(ServerRequestException.class, () -> HttpPostClient.partialPostUploadData(url + "/redirect", 0, "content1=payload"));
    }

    @Test
    void downloadAndMetadataGetRejectErrorBodies() {
        server.createContext("/", exchange -> respond(exchange, 404));

        final var error = assertThrows(ServerRequestException.class, () -> HttpGetClient.partialGetDownloadData(url, 0));

        assertTrue(error.getMessage().contains("HTTP 404"));
        assertThrows(ServerRequestException.class, () -> HttpGetClient.get(url));
    }

    @Test
    void downloadRetainsBytesReceivedBeforeTheBodyTimesOut() throws ServerRequestException {
        server.createContext("/", this::stallResponseBody);

        final TransferTestResult result = HttpGetClient.download(url, Deadline.after(Duration.ofSeconds(1)));

        assertEquals((long) BODY.length, result.getBytes());
    }

    @Test
    void metadataDeadlineCoversTheResponseBody() {
        server.createContext("/", this::stallResponseBody);

        final var error = assertThrows(ServerRequestException.class,
                () -> HttpGetClient.get(url, Deadline.after(Duration.ofSeconds(1))));

        assertInstanceOf(TimeoutException.class, error.getCause());
    }

    @Test
    void interruptingMetadataRequestPreservesTheInterruptFlag() throws Exception {
        final CountDownLatch receiving = new CountDownLatch(1);
        server.createContext("/", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, BODY.length);
                receiving.countDown();
                waitForRelease();
            }
        });
        final FutureTask<Boolean> request = new FutureTask<>(() -> {
            final var error = assertThrows(ServerRequestException.class, () -> HttpGetClient.get(url));
            assertInstanceOf(InterruptedException.class, error.getCause());
            return Thread.currentThread().isInterrupted();
        });
        final Thread caller = new Thread(request);
        caller.start();
        try {
            assertTrue(receiving.await(2, TimeUnit.SECONDS));
            caller.interrupt();
            assertTrue(request.get(2, TimeUnit.SECONDS));
        } finally {
            request.cancel(true);
        }
    }

    @Test
    void latencySelectionSkipsServersWithHttpErrors() throws MissingResultException {
        server.createContext("/unavailable/latency.txt", exchange -> respond(exchange, 503));
        server.createContext("/available/latency.txt", exchange -> respondWithLatency(exchange, 0));
        final Server unavailable = new Server();
        unavailable.setId(1);
        unavailable.setUrl(url + "/unavailable/upload.php");
        unavailable.setLat(10.0);
        unavailable.setLon(20.0);
        final Server available = new Server();
        available.setId(2);
        available.setUrl(url + "/available/upload.php?uploadOnly=1");
        available.setLat(10.0);
        available.setLon(20.0);
        final var candidates =
                ServerSettingsService.findClosestCandidates(10.0, 20.0, 2, DistanceUnit.KILOMETER, List.of(unavailable, available));

        assertEquals(available, LatencyService.getFastestCandidate(candidates).getKey());
        assertThrows(MissingResultException.class, () -> LatencyService.getFastestCandidate(candidates.subList(0, 1)));
    }

    @Test
    void latencyMeasuresTheFullResponseFromTheUploadDirectory() throws ServerRequestException {
        final long responseDelayMillis = 150;
        final AtomicReference<String> query = new AtomicReference<>();
        server.createContext("/speedtest/latency.txt", exchange -> {
            query.set(exchange.getRequestURI().getRawQuery());
            respondWithLatency(exchange, responseDelayMillis);
        });

        final List<Long> latencies = LatencyService.testLatency(url + "/speedtest/upload.php?uploadOnly=1#fragment", 1);

        assertEquals(1, latencies.size());
        assertTrue(query.get().matches("x=-?\\d+"));
        assertTrue(latencies.get(0) >= responseDelayMillis);
    }

    @Test
    void sharingChecksTheResponseStatus() throws ServerRequestException {
        server.createContext("/ok", exchange -> respond(exchange, 200));
        server.createContext("/error", exchange -> respond(exchange, 500));

        assertEquals(new String(BODY, StandardCharsets.UTF_8), HttpPostClient.postBodyWithSharedData(url + "/ok", "ping=1"));
        assertThrows(ServerRequestException.class, () -> HttpPostClient.postBodyWithSharedData(url + "/error", "ping=1"));
    }

    @Test
    void uploadDeadlineDropsAnUnconfirmedPostAndSkipsQueuedRequests() {
        final AtomicInteger requests = new AtomicInteger();
        server.createContext("/", exchange -> {
            try (exchange) {
                requests.incrementAndGet();
                exchange.getRequestBody().readAllBytes();
                waitForRelease();
            }
        });

        assertThrows(MissingResultException.class, () -> UploadService.testUpload(url, new UploadSetting(1, 7, 1, 1), 1, () -> {
        }));

        assertEquals(1, requests.get());
    }

    @Test
    void expiredRequestsSkipTheNetwork() throws ServerRequestException {
        final AtomicInteger requests = new AtomicInteger();
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            respond(exchange, 200);
        });
        final long expired = System.currentTimeMillis() - 1;

        assertEquals(0L, HttpPostClient.partialPostUploadData(url, expired, "content1=payload").getBytes());
        assertEquals(0L, HttpGetClient.partialGetDownloadData(url, expired).getBytes());
        assertEquals(0, requests.get());
    }

    @Test
    void downloadPhaseAggregatesSuccessfulResponses() throws InterruptedException, MissingResultException {
        final AtomicInteger requests = new AtomicInteger();
        server.createContext("/speedtest/", exchange -> {
            requests.incrementAndGet();
            final boolean isProbe = exchange.getRequestURI().getPath().matches("/speedtest/random\\d+x\\d+\\.jpg")
                    && exchange.getRequestURI().getQuery() == null;
            respond(exchange, isProbe ? 200 : 404);
        });

        final TransferTestResult result = DownloadService.testDownload(url + "/speedtest/upload.php?uploadOnly=1",
                new DownloadSetting(3, 1), () -> {
                });

        assertEquals(10, requests.get());
        assertEquals(10L * BODY.length, result.getBytes());
        assertTrue(Double.isFinite(result.getRateInMbps()));
        assertTrue(result.getRateInMbps() > 0);
    }

    private static void respond(final HttpExchange exchange, final int status) throws IOException {
        try (exchange) {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(status, BODY.length);
            exchange.getResponseBody().write(BODY);
        }
    }

    private static void respondWithLatency(final HttpExchange exchange, final long delayMillis) throws IOException {
        try (exchange) {
            exchange.sendResponseHeaders(200, LATENCY_BODY.length);
            Thread.sleep(delayMillis);
            exchange.getResponseBody().write(LATENCY_BODY);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void stallResponseBody(final HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.sendResponseHeaders(200, 2L * BODY.length);
            exchange.getResponseBody().write(BODY);
            exchange.getResponseBody().flush();
            waitForRelease();
        }
    }

    private void waitForRelease() {
        try {
            release.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
