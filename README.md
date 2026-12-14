[![Maven Package](https://github.com/BernhardAngerer/simple-speedtest-client/actions/workflows/maven-publish.yml/badge.svg)](https://github.com/BernhardAngerer/simple-speedtest-client/actions/workflows/maven-publish.yml)
[![Maven Package](https://github.com/BernhardAngerer/simple-speedtest-client/actions/workflows/maven-verify.yml/badge.svg?branch=main)](https://github.com/BernhardAngerer/simple-speedtest-client/actions/workflows/maven-verify.yml)

# ⏱️ Simple Speedtest-Client

A **Java library and CLI** tool for measuring internet bandwidth using [speedtest.net](https://www.speedtest.net/).  
This is a lightweight Java-based implementation inspired by [Matt Martz’s speedtest-cli](https://github.com/sivel/speedtest-cli).

## ✅ Features

- Perform download, upload, and latency tests
- (Auto-) Select best server based on ping
- Share result as a Speedtest.net image
- Use as a CLI or embed as a Java library

## 🧰 Requirements
- Java 17+
- Maven

## ⚙️ Build Instructions
To build the project and create a JAR file:
```bash
mvn clean install
```
Maven runs local tests by default, including loopback HTTP transfers and packaged CLI checks.
Run `mvn verify -Plive-smoke` to opt in to tests against public Speedtest servers, or run the **Live Speedtest smoke tests** workflow manually.
The JAR will be located in target/, e.g.:
```bash
target/simple-speedtest-client-3.0.1.jar
```

## 🚀 Usage

### 💻 CLI Usage
To run the CLI client:
```bash
java -jar simple-speedtest-client-3.0.1.jar
```

Use `--help` for CLI usage. Exit codes are `0` for success, `1` for runtime or output errors, and `2` for invalid arguments or an unknown host.
JSON, XML, and CSV are written to stdout in UTF-8. Diagnostics go to stderr. XML timestamps use ISO 8601 local date-time values.
If sharing fails, the CLI still prints the measurement and reports a warning on stderr.

#### 🔧 CLI Options
```bash
usage: Optional parameters:
 -h,--dedicatedServerHost <HOST>   Dedicated server host to run the tests
                                   against
 -l,--listServerHosts              Provide a list of server hosts to run
                                   the tests against
 -nd,--noDownload                  Do not perform download test
 -nu,--noUpload                    Do not perform upload test
 -of,--outputFormat <FORMAT>       Output format of results (default:
                                   console)
                                   Available formats:
                                   console — human-readable output to the
                                   console
                                   json    — machine-readable JSON format
                                   xml     — machine-readable XML format
                                   csv     — comma-separated values format
 -s,--share                        Generate and provide an URL to the
                                   speedtest.net share results image

```

#### 📈 Example Output
```bash
$ java -jar simple-speedtest-client-3.0.1.jar 

Retrieving speedtest.net configuration...
Testing from Telekom Austria (193.81.52.87, AT)...
Retrieving speedtest.net server list...
Selecting best server based on ping...
Hosted by COSYS DATA GmbH (Vienna, AT) [9,46 km]: 18,00 ms
Testing download speed........................................
Download: 54,26 Mbits/s
Testing upload speed...................................................
Upload: 19,19 Mbits/s
```

### 📚 Java Library Usage
Use the library directly in Java:
```java
try {
    // This is a blocking call. Server discovery and latency probes run before
    // the download and upload phases, which each have a server-configured time budget.
    // Consider running it in a background thread if used in a GUI or server application.
    SpeedtestResult result = SpeedtestController.runSpeedTest();

    System.out.printf("Download: %.2f Mbps%n", result.getDownload().getRateInMbps());
    System.out.printf("Upload: %.2f Mbps%n", result.getUpload().getRateInMbps());
    System.out.printf("Latency: %.2f ms%n", result.getLatency().getLatency());
    System.out.printf("Server: %s (%s, %s)%n",
                        result.getServer().getSponsor(),
                        result.getServer().getCity(),
                        result.getServer().getIsoAlpha2CountryCode());
} catch (SpeedtestException e) {
    e.printStackTrace();
}
```

Config, server list, latency, and share requests have a 10-second limit per request, including the response body. Download and upload
requests share their phase's time budget. Transfer byte totals are exposed as `Long` via `TransferTestResult.getBytes()`.
Reported latency is the average HTTP round-trip time in milliseconds. Server directory requests use HTTPS, and distinct servers at
the same distance remain eligible for latency probes.

#### 📈 Example Output
```bash
Download: 156,19 Mbps
Upload: 16,33 Mbps
Latency: 21,33 ms
Server: Timewarp IT Consulting GmbH (Vienna, AT)
```

## 📦 Dependency (Maven / Gradle)
Add the dependency via JitPack:
https://jitpack.io/private#BernhardAngerer/simple-speedtest-client/3.0.1
