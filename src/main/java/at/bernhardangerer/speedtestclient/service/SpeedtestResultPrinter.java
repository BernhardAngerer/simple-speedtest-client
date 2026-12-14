package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.model.Client;
import at.bernhardangerer.speedtestclient.model.LatencyTestResult;
import at.bernhardangerer.speedtestclient.model.Server;
import at.bernhardangerer.speedtestclient.model.SpeedtestResult;
import at.bernhardangerer.speedtestclient.model.TransferTestResult;
import at.bernhardangerer.speedtestclient.util.Constant;
import at.bernhardangerer.speedtestclient.util.CsvUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.util.Arrays;
import java.util.List;

public final class SpeedtestResultPrinter {

    private SpeedtestResultPrinter() {
    }

    public static void printJson(final SpeedtestResult speedtestResult) {
        if (speedtestResult == null) {
            return;
        }
        final ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        ResultOutput.printJson(speedtestResult, objectMapper);
    }

    public static void printXml(final SpeedtestResult speedtestResult) {
        if (speedtestResult == null) {
            return;
        }
        ResultOutput.printXml(speedtestResult);
    }

    public static void printCsv(final SpeedtestResult speedtestResult, final String delimiter) {
        if (speedtestResult == null) {
            return;
        }
        final String finalDelimiter = delimiter != null && !delimiter.isEmpty() ? delimiter : Constant.COMMA;

        final List<String> keys = Arrays.asList("startTime", "endTime", "clientIp", "clientLat", "clientLon",
                "clientIsp", "clientIspRating", "clientCountry", "serverId", "serverCity", "serverHost", "serverCountry",
                "serverLat", "serverLon", "serverSponsor", "serverUrl", "latencyMs", "distanceKm", "downloadMbps",
                "downloadBytes", "downloadDurationMs", "uploadMbps", "uploadBytes", "uploadDurationMs", "shareUrl");
        final List<Object> unformattedValues = createCsvValueList(speedtestResult);
        final List<String> formattedValues = CsvUtil.formatCsvValues(unformattedValues, finalDelimiter);
        ResultOutput.write(CsvUtil.joinStrings(keys, finalDelimiter) + System.lineSeparator()
                + CsvUtil.joinStrings(formattedValues, finalDelimiter) + System.lineSeparator());
    }

    private static List<Object> createCsvValueList(final SpeedtestResult speedtestResult) {
        final Client c = speedtestResult.getClient();
        final Server s = speedtestResult.getServer();
        final LatencyTestResult l = speedtestResult.getLatency();
        final TransferTestResult d = speedtestResult.getDownload();
        final TransferTestResult u = speedtestResult.getUpload();

        return Arrays.asList(
                speedtestResult.getStartTime(),
                speedtestResult.getEndTime(),
                c != null ? c.getIpAddress() : null,
                c != null ? c.getLat() : null,
                c != null ? c.getLon() : null,
                c != null ? c.getIsp() : null,
                c != null ? c.getIspRating() : null,
                c != null ? c.getIsoAlpha2CountryCode() : null,
                s != null ? s.getId() : null,
                s != null ? s.getCity() : null,
                s != null ? s.getHost() : null,
                s != null ? s.getCountry() : null,
                s != null ? s.getLat() : null,
                s != null ? s.getLon() : null,
                s != null ? s.getSponsor() : null,
                s != null ? s.getUrl() : null,
                l != null ? l.getLatency() : null,
                l != null ? l.getDistance() : null,
                d != null ? d.getRateInMbps() : null,
                d != null ? d.getBytes() : null,
                d != null ? d.getDurationInMs() : null,
                u != null ? u.getRateInMbps() : null,
                u != null ? u.getBytes() : null,
                u != null ? u.getDurationInMs() : null,
                speedtestResult.getShareUrl()
        );
    }

}
