package at.bernhardangerer.speedtestclient.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpeedtestCliProcessIT {
    @TempDir
    private Path outputDirectory;

    @Test
    void helpExitsSuccessfullyAndWritesToStdout() throws IOException, InterruptedException {
        final ProcessOutput output = runJar("--help");

        assertEquals(0, output.exitCode());
        assertTrue(output.stdout().contains("--outputFormat"));
        assertTrue(output.stderr().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"--unknown-option", "--outputFormat=bogus", "--outputFormat=", "--dedicatedServerHost=", "unexpected"})
    void invalidArgumentsExitWithUsageErrorAndLeaveStdoutEmpty(final String argument) throws IOException, InterruptedException {
        final ProcessOutput output = runJar(argument);

        assertEquals(2, output.exitCode());
        assertTrue(output.stdout().isEmpty());
        assertTrue(output.stderr().contains("Run with --help for usage."));
    }

    private ProcessOutput runJar(final String argument) throws IOException, InterruptedException {
        final Path stdout = outputDirectory.resolve("stdout");
        final Path stderr = outputDirectory.resolve("stderr");
        final String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        final Process process = new ProcessBuilder(java, "-jar", System.getProperty("speedtest.cli.jar"), argument)
                .redirectOutput(stdout.toFile())
                .redirectError(stderr.toFile())
                .start();
        try {
            assertTrue(process.waitFor(10, TimeUnit.SECONDS), "CLI process did not exit");
            return new ProcessOutput(process.exitValue(), Files.readString(stdout), Files.readString(stderr));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    private record ProcessOutput(int exitCode, String stdout, String stderr) {
    }
}
