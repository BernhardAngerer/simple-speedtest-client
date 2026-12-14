package at.bernhardangerer.speedtestclient.util;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.CommandLineParser;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;
import org.apache.commons.cli.help.HelpFormatter;
import org.apache.commons.cli.help.TextHelpAppendable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class CommandLineUtil {
    public static final String NO_DOWNLOAD = "noDownload";
    public static final String NO_UPLOAD = "noUpload";
    public static final String SHARE = "share";
    public static final String DEDICATED_SERVER_HOST = "dedicatedServerHost";
    public static final String LIST_SERVER_HOSTS = "listServerHosts";
    public static final String OUTPUT_FORMAT = "outputFormat";
    public static final String HELP = "help";
    public static final String HOST = "HOST";
    public static final String FORMAT = "FORMAT";

    private CommandLineUtil() {
    }

    public static CommandLine getCommandLine(final Options options, final String[] args) throws IOException {
        final CommandLineParser parser = new DefaultParser();
        CommandLine line = null;
        try {
            line = parser.parse(options, args);
        } catch (ParseException e) {
            printHelp(options);
        }
        return line;
    }

    public static CommandLine parseCommandLine(final Options options, final String[] args) throws ParseException {
        final CommandLine line = DefaultParser.builder().setAllowPartialMatching(false).get().parse(options, args);
        if (!line.getArgList().isEmpty()) {
            throw new ParseException("Unexpected arguments: " + String.join(" ", line.getArgList()));
        }
        return line;
    }

    public static Options createOptions() {
        final Options options = new Options();
        options.addOption(createOption("nd", NO_DOWNLOAD, null, "Do not perform download test"));
        options.addOption(createOption("nu", NO_UPLOAD, null, "Do not perform upload test"));
        options.addOption(createOption("s", SHARE, null, "Generate and provide an URL to the speedtest.net share results image"));
        options.addOption(createOption("h", DEDICATED_SERVER_HOST, HOST, "Dedicated server host to run the tests against"));
        options.addOption(createOption("l", LIST_SERVER_HOSTS, null, "Provide a list of server hosts to run the tests against"));
        options.addOption(Option.builder().longOpt(HELP).desc("Show this help").get());
        options.addOption(createOption("of", OUTPUT_FORMAT, FORMAT, """
                Output format of results (default: console)
                Available formats:
                console — human-readable output to the console
                json    — machine-readable JSON format
                xml     — machine-readable XML format
                csv     — comma-separated values format"""));
        return options;
    }

    private static Option createOption(final String shortName, final String longName, final String argName, final String description) {
        return Option.builder(shortName)
                .longOpt(longName)
                .argName(argName)
                .desc(description)
                .hasArg(argName != null)
                .get();
    }

    public static void printHelp(final Options options) throws IOException {
        final StringBuilder help = new StringBuilder();
        final HelpFormatter formatter = HelpFormatter.builder()
                .setShowSince(false)
                .setHelpAppendable(new TextHelpAppendable(help))
                .get();
        formatter.printHelp("Optional parameters:", null, options, null, false);
        System.out.writeBytes(help.toString().getBytes(StandardCharsets.UTF_8));
    }

}
