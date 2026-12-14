package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.MissingResultException;
import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.model.LatencyTestResult;
import at.bernhardangerer.speedtestclient.model.Server;
import at.bernhardangerer.speedtestclient.model.ServerCandidate;
import at.bernhardangerer.speedtestclient.util.Util;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public final class LatencyService {
    private static final Logger logger = LogManager.getLogger(LatencyService.class);
    private static final String TEST_FILE = "latency.txt?x=";
    private static final String EXPECTED_BODY = "test=test\n";
    private static final String INVALID_SERVER_MAP = "Invalid server map";

    private LatencyService() {
    }

    public static List<Long> testLatency(final String serverUrl, final int limit) throws ServerRequestException {
        return probeLatencyNanos(serverUrl, limit).stream().map(TimeUnit.NANOSECONDS::toMillis)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static List<Long> probeLatencyNanos(final String serverUrl, final int limit) throws ServerRequestException {
        if (serverUrl != null && limit > 0) {
            final URI directory = ServerProbeUrl.directory(serverUrl);
            final List<Long> latencies = new ArrayList<>();
            for (int iter = 0; iter < limit; iter++) {
                final String testUrl = directory.resolve(TEST_FILE + System.nanoTime()).toString();
                final long started = System.nanoTime();
                try {
                    final byte[] bytes = HttpGetClient.get(testUrl);
                    final long elapsed = System.nanoTime() - started;
                    if (EXPECTED_BODY.equals(new String(bytes, StandardCharsets.UTF_8))) {
                        latencies.add(elapsed);
                    }
                } catch (ServerRequestException e) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw e;
                    }
                    logger.warn("Latency request failed for URL {}: {}", testUrl, e.getMessage());
                }
            }
            if (!latencies.isEmpty()) {
                return latencies;
            } else {
                throw new ServerRequestException("Failed to retrieve latency results for server: " + serverUrl);
            }
        } else {
            throw new IllegalArgumentException("Invalid server URL or limit");
        }
    }

    public static Map<Server, LatencyTestResult> findServerLatencies(final Map<Double, Server> serverMap) throws MissingResultException {
        if (serverMap == null || serverMap.isEmpty()) {
            throw new IllegalArgumentException(INVALID_SERVER_MAP);
        }
        final List<ServerCandidate> candidates = serverMap.entrySet().stream()
                .filter(entry -> entry.getKey() != null && entry.getValue() != null)
                .map(entry -> new ServerCandidate(entry.getValue(), entry.getKey()))
                .toList();
        return findCandidateLatencies(candidates);
    }

    private static Map<Server, LatencyTestResult> findCandidateLatencies(final List<ServerCandidate> candidates)
            throws MissingResultException {
        final int testsPerServer = Integer.parseInt(Objects.requireNonNull(Util.getConfigProperty("Latency.testsPerServer.maxNumber")));
        final Map<Server, LatencyTestResult> results = new LinkedHashMap<>();
        for (ServerCandidate candidate : candidates) {
            final Server server = candidate.server();
            try {
                final double averageNanos = calculateAverage(probeLatencyNanos(server.getUrl(), testsPerServer));
                final double averageMillis = averageNanos / TimeUnit.MILLISECONDS.toNanos(1);
                results.put(server, new LatencyTestResult(averageMillis, candidate.distance()));
            } catch (ServerRequestException | MissingResultException | IllegalArgumentException e) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new MissingResultException("Interrupted while testing server latency");
                }
                logger.warn("Error evaluating server latency for {}: {}", server.getHost(), e.getMessage());
            }
        }
        if (results.isEmpty()) {
            throw new MissingResultException("Empty map for latency tests");
        }
        return results;
    }

    public static Map.Entry<Server, LatencyTestResult> getFastestServer(final Map<Double, Server> serverMap) throws MissingResultException {
        return fastest(findServerLatencies(serverMap));
    }

    public static Map.Entry<Server, LatencyTestResult> getFastestCandidate(final List<ServerCandidate> candidates)
            throws MissingResultException {
        if (candidates == null || candidates.isEmpty()) {
            throw new IllegalArgumentException("Invalid server candidates");
        }
        return fastest(findCandidateLatencies(candidates));
    }

    private static Entry<Server, LatencyTestResult> fastest(final Map<Server, LatencyTestResult> results) throws MissingResultException {
        return results.entrySet().stream()
                .min(Comparator.comparing(entry -> entry.getValue().getLatency()))
                .orElseThrow(MissingResultException::new);
    }

    public static double calculateAverage(final List<Long> list) throws MissingResultException {
        if (list != null && !list.isEmpty()) {
            return list.stream()
                    .filter(Objects::nonNull)
                    .mapToLong(Long::longValue)
                    .average()
                    .orElseThrow(() -> new MissingResultException("Unable to calculate average"));
        } else {
            throw new IllegalArgumentException("Invalid List of Latency");
        }
    }
}
