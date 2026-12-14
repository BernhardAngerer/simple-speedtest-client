package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.MissingResultException;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("checkstyle:AbstractClassName")
class AbstractTransferServiceTest {

    @Test
    public void testTransferInvalidParameter() {
        assertThrows(IllegalArgumentException.class, () -> AbstractTransferService.testTransfer(null, 0));
    }

    @Test
    void sumsLargeTransfersUsingTheMeasurementWindow() throws InterruptedException, MissingResultException {
        final long second = TimeUnit.SECONDS.toNanos(1);
        final Deadline elapsed = new Deadline(System.nanoTime() - second, second);
        final TransferTestResult result = AbstractTransferService.testTransfer(List.of(
                () -> new TransferTestResult(1_500_000_000, 50L),
                () -> new TransferTestResult(1_500_000_000, 950L)), 4, elapsed);

        assertEquals(3_000_000_000L, result.getBytes());
        assertEquals(1_000L, result.getDurationInMs());
        assertEquals(24_000.0, result.getRateInMbps());
    }

    @Test
    void measuresFastWorkEvenWhenTheTasksReportZeroMilliseconds() throws InterruptedException, MissingResultException {
        final TransferTestResult result = AbstractTransferService.testTransfer(List.of(
                () -> new TransferTestResult(1_024, 0L)), 4);

        assertEquals(1_024L, result.getBytes());
        assertTrue(Double.isFinite(result.getRateInMbps()));
        assertTrue(result.getRateInMbps() > 0);
    }

    @Test
    void rejectsMeasurementsWithoutTransferredBytes() {
        assertThrows(MissingResultException.class, () -> AbstractTransferService.testTransfer(List.of(
                () -> new TransferTestResult(0, 0L)), 1));
    }

}
