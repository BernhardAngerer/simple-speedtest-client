package at.bernhardangerer.speedtestclient.model;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.concurrent.TimeUnit;

@Data
@NoArgsConstructor
public final class TransferTestResult {

    private Double rateInMbps;
    private Long bytes;
    private Long durationInMs;

    public TransferTestResult(final Integer bytes, final Long durationInMs) {
        this(null, bytes, durationInMs);
    }

    public TransferTestResult(final Double rateInMbps, final Integer bytes, final Long durationInMs) {
        this.rateInMbps = rateInMbps;
        this.bytes = bytes == null ? null : bytes.longValue();
        this.durationInMs = durationInMs;
    }

    public static TransferTestResult fromTransfer(final Double rateInMbps, final long bytes, final long durationInNanos) {
        final TransferTestResult result = new TransferTestResult();
        result.setRateInMbps(rateInMbps);
        result.setBytes(bytes);
        result.setDurationInMs(TimeUnit.NANOSECONDS.toMillis(durationInNanos));
        return result;
    }

}
