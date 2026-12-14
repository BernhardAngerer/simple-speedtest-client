package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("live")
public final class HttpGetClientIT {

    @Test
    public void get() throws ServerRequestException {
        final byte[] result = HttpGetClient.get("https://www.speedtest.net/speedtest-servers-static.php");
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.length > 0);
    }

    @Test
    public void partialGetDownloadData() throws ServerRequestException {
        final TransferTestResult result =
                HttpGetClient.partialGetDownloadData("http://sp1.telekom.sk:8080/speedtest/random350x350.jpg", 0);
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.getBytes() > 0);
        Assertions.assertTrue(result.getDurationInMs() > 0);
    }

}
