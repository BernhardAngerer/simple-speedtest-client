package at.bernhardangerer.speedtestclient.controller;

import at.bernhardangerer.speedtestclient.exception.MissingResultException;
import at.bernhardangerer.speedtestclient.exception.ParsingException;
import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.exception.SpeedtestException;
import at.bernhardangerer.speedtestclient.model.Server;
import at.bernhardangerer.speedtestclient.model.SpeedtestResult;
import at.bernhardangerer.speedtestclient.service.SpeedtestCliService;
import at.bernhardangerer.speedtestclient.type.DistanceUnit;
import at.bernhardangerer.speedtestclient.type.OutputFormat;
import at.bernhardangerer.speedtestclient.util.Util;
import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;

import java.io.IOException;

import static at.bernhardangerer.speedtestclient.controller.SpeedtestController.runSpeedTest;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.DEDICATED_SERVER_HOST;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.HELP;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.LIST_SERVER_HOSTS;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.NO_DOWNLOAD;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.NO_UPLOAD;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.OUTPUT_FORMAT;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.SHARE;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.createOptions;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.parseCommandLine;
import static at.bernhardangerer.speedtestclient.util.CommandLineUtil.printHelp;

public final class SpeedtestCli {
    private static final int SUCCESS = 0;
    private static final int FAILURE = 1;
    private static final int USAGE_ERROR = 2;
    private static final String ERROR_PREFIX = "Error: ";

    private SpeedtestCli() {
    }

    @SuppressWarnings("checkstyle:UncommentedMain")
    public static void main(final String[] args) {
        System.exit(run(args));
    }

    static int run(final String[] args) {
        try {
            final Options options = createOptions();
            execute(parseCommandLine(options, args), options);
            if (System.out.checkError()) {
                System.err.println("Error: failed to write to standard output");
                return FAILURE;
            }
            return SUCCESS;
        } catch (ParseException e) {
            System.err.println(ERROR_PREFIX + e.getMessage());
            System.err.println("Run with --help for usage.");
            return USAGE_ERROR;
        } catch (Exception e) {
            System.err.println(ERROR_PREFIX + e.getMessage());
            return FAILURE;
        }
    }

    private static void execute(final CommandLine cmd, final Options options)
            throws ParseException, IOException, MissingResultException, ServerRequestException, ParsingException, SpeedtestException {
        if (cmd.hasOption(HELP)) {
            printHelp(options);
            return;
        }
        final OutputFormat outputFormat = outputFormat(cmd);
        if (cmd.hasOption(DEDICATED_SERVER_HOST)) {
            requiredValue(cmd, DEDICATED_SERVER_HOST);
        }
        if (cmd.hasOption(LIST_SERVER_HOSTS)) {
            SpeedtestCliService.processListServerHostsOption(outputFormat);
            return;
        }

        Server dedicatedServer = null;
        if (cmd.hasOption(DEDICATED_SERVER_HOST)) {
            dedicatedServer = SpeedtestCliService.getDedicatedServer(cmd);
            if (dedicatedServer == null) {
                throw new ParseException("The provided host is not in the list of valid server hosts!");
            }
        }

        final SpeedtestResult result = runSpeedTest(DistanceUnit.fromAbbreviation(Util.getConfigProperty("DistanceUnit.default")),
                !cmd.hasOption(NO_DOWNLOAD), !cmd.hasOption(NO_UPLOAD), cmd.hasOption(SHARE),
                outputFormat == OutputFormat.CONSOLE, dedicatedServer);
        if (outputFormat != OutputFormat.CONSOLE) {
            SpeedtestCliService.processSpeedtestResult(result, outputFormat);
        }
    }

    private static OutputFormat outputFormat(final CommandLine cmd) throws ParseException {
        if (!cmd.hasOption(OUTPUT_FORMAT)) {
            return OutputFormat.CONSOLE;
        }
        try {
            return OutputFormat.fromString(requiredValue(cmd, OUTPUT_FORMAT));
        } catch (IllegalArgumentException e) {
            throw new ParseException(e.getMessage());
        }
    }

    private static String requiredValue(final CommandLine cmd, final String option) throws ParseException {
        final Object value = cmd.getParsedOptionValue(option);
        if (value == null || value.toString().isBlank()) {
            throw new ParseException("Missing value for --" + option);
        }
        return value.toString().trim();
    }
}
