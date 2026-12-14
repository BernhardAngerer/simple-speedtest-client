package at.bernhardangerer.speedtestclient.controller;

import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.fixture.ClientFixture;
import at.bernhardangerer.speedtestclient.fixture.ServerFixture;
import at.bernhardangerer.speedtestclient.model.ConfigSetting;
import at.bernhardangerer.speedtestclient.model.DownloadSetting;
import at.bernhardangerer.speedtestclient.model.ServerCandidate;
import at.bernhardangerer.speedtestclient.model.SpeedtestResult;
import at.bernhardangerer.speedtestclient.model.UploadSetting;
import at.bernhardangerer.speedtestclient.service.ConfigSettingsService;
import at.bernhardangerer.speedtestclient.service.ServerSettingsService;
import at.bernhardangerer.speedtestclient.service.ShareUrlService;
import at.bernhardangerer.speedtestclient.type.DistanceUnit;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.xml.bind.JAXBContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

@Timeout(20)
class LocalSpeedtestTest {
    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;
    private final PrintStream originalErr = System.err;

    @BeforeEach
    void captureOutput() {
        System.setOut(new PrintStream(stdout, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(stderr, true, StandardCharsets.UTF_8));
    }

    @AfterEach
    void restoreOutput() {
        System.setOut(originalOut);
        System.setErr(originalErr);
    }

    @Test
    void xmlContainsRealLoopbackResultsAndTimestampsEvenWhenSharingFails() throws Exception {
        final HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final var host = ServerFixture.create();
        host.setUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/speedtest/upload.php");
        host.setSponsor("München");
        server.createContext("/speedtest/", LocalSpeedtestTest::respondToProbe);
        server.start();
        try (var configMock = mockStatic(ConfigSettingsService.class);
             var discoveryMock = mockStatic(ServerSettingsService.class);
             var shareMock = mockStatic(ShareUrlService.class)) {
            final ConfigSetting config = createConfig();
            configMock.when(ConfigSettingsService::requestSetting).thenReturn(config);
            discoveryMock.when(() -> ServerSettingsService.requestServerList(1)).thenReturn(List.of(host));
            discoveryMock.when(() -> ServerSettingsService.findClosestCandidates(anyDouble(), anyDouble(), anyInt(),
                    any(DistanceUnit.class), anyList())).thenReturn(List.of(new ServerCandidate(host, 0)));
            shareMock.when(() -> ShareUrlService.createShareUrl(anyInt(), anyDouble(), anyDouble(), anyDouble()))
                    .thenThrow(new ServerRequestException("Sharing unavailable"));

            assertEquals(0, SpeedtestCli.run(new String[]{"--outputFormat", "xml", "--share"}));

            final String xml = stdout.toString(StandardCharsets.UTF_8);
            final var unmarshaller = JAXBContext.newInstance(SpeedtestResult.class).createUnmarshaller();
            final SpeedtestResult result = (SpeedtestResult) unmarshaller.unmarshal(new StringReader(xml));
            assertNotNull(result.getStartTime());
            assertNotNull(result.getEndTime());
            assertFalse(result.getEndTime().isBefore(result.getStartTime()));
            assertTrue(result.getDownload().getBytes() > 0);
            assertTrue(result.getUpload().getBytes() > 0);
            assertEquals("München", result.getServer().getSponsor());
            assertTrue(stderr.toString(StandardCharsets.UTF_8).contains("Sharing unavailable"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void requestFailureReturnsRuntimeErrorAndLeavesStdoutEmpty() {
        try (var configMock = mockStatic(ConfigSettingsService.class)) {
            configMock.when(ConfigSettingsService::requestSetting).thenThrow(new ServerRequestException("Directory unreachable"));

            assertEquals(1, SpeedtestCli.run(new String[]{"--outputFormat", "json"}));

            assertEquals(0, stdout.size());
            assertTrue(stderr.toString(StandardCharsets.UTF_8).contains("Directory unreachable"));
        }
    }

    @Test
    void serializationFailureReturnsRuntimeErrorAndLeavesStdoutEmpty() {
        final SpeedtestResult broken = mock(SpeedtestResult.class);
        when(broken.getClient()).thenThrow(new IllegalStateException("Broken client"));
        try (var controller = mockStatic(SpeedtestController.class)) {
            controller.when(() -> SpeedtestController.runSpeedTest(any(), anyBoolean(), anyBoolean(), anyBoolean(), anyBoolean(), any()))
                    .thenReturn(broken);

            assertEquals(1, SpeedtestCli.run(new String[]{"--outputFormat", "json"}));

            assertEquals(0, stdout.size());
            assertTrue(stderr.toString(StandardCharsets.UTF_8).contains("Failed to serialize result to JSON"));
        }
    }

    @Test
    void writeFailureReturnsRuntimeError() {
        System.setOut(new PrintStream(new OutputStream() {
            @Override
            public void write(final int value) throws IOException {
                throw new IOException("Broken pipe");
            }
        }, true, StandardCharsets.UTF_8));

        assertEquals(1, SpeedtestCli.run(new String[]{"--help"}));
        assertTrue(stderr.toString(StandardCharsets.UTF_8).contains("failed to write to standard output"));
    }

    private static ConfigSetting createConfig() {
        final ConfigSetting config = new ConfigSetting();
        config.setClient(ClientFixture.create());
        config.setDownload(new DownloadSetting(5, 1));
        config.setUpload(new UploadSetting(7, 1, 1, 5));
        return config;
    }

    private static void respondToProbe(final HttpExchange exchange) throws IOException {
        try (exchange) {
            if ("POST".equals(exchange.getRequestMethod())) {
                exchange.getRequestBody().transferTo(OutputStream.nullOutputStream());
                exchange.sendResponseHeaders(204, -1);
            } else {
                final byte[] response = "test=test\n".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
        }
    }
}
