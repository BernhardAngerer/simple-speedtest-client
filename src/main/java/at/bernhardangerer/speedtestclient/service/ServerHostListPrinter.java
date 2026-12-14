package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.model.Server;
import at.bernhardangerer.speedtestclient.model.Servers;
import at.bernhardangerer.speedtestclient.util.Constant;
import at.bernhardangerer.speedtestclient.util.CsvUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.List;

public final class ServerHostListPrinter {

    private ServerHostListPrinter() {
    }

    public static void printJson(final List<Server> servers) {
        if (isEmptyOrNull(servers)) {
            return;
        }
        ResultOutput.printJson(servers, new ObjectMapper());
    }

    public static void printXml(final List<Server> servers) {
        if (isEmptyOrNull(servers)) {
            return;
        }
        ResultOutput.printXml(new Servers(servers));
    }

    public static void printCsv(final List<Server> servers, final String delimiter) {
        if (isEmptyOrNull(servers)) {
            return;
        }
        final String finalDelimiter = delimiter != null && !delimiter.isEmpty() ? delimiter : Constant.COMMA;

        final List<String> keys = Arrays.asList("id", "sponsor", "city", "country", "countryCode", "host", "url", "lat", "lon");
        final StringBuilder document = new StringBuilder(CsvUtil.joinStrings(keys, finalDelimiter)).append(System.lineSeparator());
        for (final Server s : servers) {
            final List<Object> unformattedValues = Arrays.asList(s.getId(), s.getSponsor(), s.getCity(), s.getCountry(),
                    s.getIsoAlpha2CountryCode(), s.getHost(), s.getUrl(), s.getLat(), s.getLon());
            final List<String> formattedValues = CsvUtil.formatCsvValues(unformattedValues, finalDelimiter);
            document.append(CsvUtil.joinStrings(formattedValues, finalDelimiter)).append(System.lineSeparator());
        }
        ResultOutput.write(document.toString());
    }

    public static void printHumanReadable(final List<Server> servers) {
        if (isEmptyOrNull(servers)) {
            return;
        }
        System.out.println("List of valid server hosts:");
        servers.forEach(server -> System.out.println(server.getHost()));
    }

    private static boolean isEmptyOrNull(final List<Server> list) {
        if (list == null || list.isEmpty()) {
            System.err.println("No servers available.");
            return true;
        }
        return false;
    }
}
