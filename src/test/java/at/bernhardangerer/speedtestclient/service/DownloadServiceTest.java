package at.bernhardangerer.speedtestclient.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

public final class DownloadServiceTest {

    @Test
    public void generateUrls() {
        final List<String> result = DownloadService.generateUrls("http://speedtest.ban.at:8080", 4);
        Assertions.assertNotNull(result);
        Assertions.assertEquals(40, result.size());
        Assertions.assertTrue(result.contains("http://speedtest.ban.at:8080/random1000x1000.jpg"));
    }

    @Test
    void acceptsDirectoryUrlsAndPreservesEscapedPaths() {
        final String expected = "http://127.0.0.1:8080/speed%20test/random350x350.jpg";
        final List<String> paths = List.of(
                "/speed%20test", "/speed%20test/", "/speed%20test/upload", "/speed%20test/upload.php?token=1#fragment");
        for (String path : paths) {
            Assertions.assertEquals(expected, DownloadService.generateUrls("http://127.0.0.1:8080" + path, 1).get(0));
        }
    }

}
