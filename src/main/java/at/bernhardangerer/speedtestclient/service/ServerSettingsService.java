package at.bernhardangerer.speedtestclient.service;

import at.bernhardangerer.speedtestclient.exception.MissingResultException;
import at.bernhardangerer.speedtestclient.exception.ParsingException;
import at.bernhardangerer.speedtestclient.exception.ServerRequestException;
import at.bernhardangerer.speedtestclient.exception.UnsupportedUnitException;
import at.bernhardangerer.speedtestclient.model.Server;
import at.bernhardangerer.speedtestclient.model.ServerCandidate;
import at.bernhardangerer.speedtestclient.model.ServerSetting;
import at.bernhardangerer.speedtestclient.type.DistanceUnit;
import at.bernhardangerer.speedtestclient.util.Util;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Unmarshaller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ServerSettingsService {
    private static final Logger logger = LogManager.getLogger(ServerSettingsService.class);
    // The shared HTTP client also blocks redirects from HTTPS to HTTP.
    private static final List<String> SERVER_URLS = List.of(
            "https://www.speedtest.net/speedtest-servers-static.php", "https://www.speedtest.net/speedtest-servers.php");

    private ServerSettingsService() {
    }

    static List<Server> getServersFromXml(final byte[] bytes) throws ParsingException, MissingResultException {
        if (bytes != null) {
            try (InputStream is = new ByteArrayInputStream(bytes)) {
                final JAXBContext jaxbContext = JAXBContext.newInstance(ServerSetting.class);
                final Unmarshaller jaxbUnmarshaller = jaxbContext.createUnmarshaller();
                final XMLInputFactory xmlInputFactory = XMLInputFactory.newFactory();
                xmlInputFactory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
                xmlInputFactory.setProperty("javax.xml.stream.isSupportingExternalEntities", false);
                final XMLStreamReader xmlStreamReader = xmlInputFactory.createXMLStreamReader(is);
                final ServerSetting serverSetting = (ServerSetting) jaxbUnmarshaller.unmarshal(xmlStreamReader);
                if (serverSetting != null && serverSetting.getServers() != null && serverSetting.getServers().getServerList() != null) {
                    return serverSetting.getServers().getServerList();
                } else {
                    throw new MissingResultException("Missing server list result");
                }
            } catch (IOException | JAXBException | XMLStreamException e) {
                throw new ParsingException(e);
            }
        } else {
            throw new IllegalArgumentException("Invalid bytes");
        }
    }

    public static List<Server> requestServerList(final int threadsPerUrl) throws MissingResultException {
        if (threadsPerUrl <= 0) {
            throw new IllegalArgumentException("Invalid number of threads per URL");
        }
        final List<Server> servers = new ArrayList<>();
        for (String url : SERVER_URLS) {
            try {
                servers.addAll(getServersFromXml(HttpGetClient.get(url + "?threads=" + threadsPerUrl)));
            } catch (ParsingException | MissingResultException | ServerRequestException e) {
                logger.warn("Failed to load server directory {}: {}", url, e.getMessage());
            }
        }
        final Set<Integer> ids = new HashSet<>();
        servers.removeIf(server -> !isNewServer(server, ids));
        if (servers.isEmpty()) {
            throw new MissingResultException("Empty server list");
        }
        return servers;
    }

    /**
     * Returns at most one server per distance. Use {@link #findClosestCandidates} to retain servers at equal distances.
     *
     * @param lat latitude of the client
     * @param lon longitude of the client
     * @param limit maximum number of distances to return
     * @param distanceUnit unit for distances in the result
     * @param serverList servers to compare
     * @return servers keyed by distance in ascending order
     * @throws MissingResultException if there are no usable candidates
     * @throws IllegalArgumentException if the limit, distance unit, or server list is invalid
     */
    public static Map<Double, Server> findClosestServers(final double lat, final double lon, final int limit,
                                                         final DistanceUnit distanceUnit, final List<Server> serverList)
            throws MissingResultException {
        if (limit <= 0) {
            throw new IllegalArgumentException("Invalid server limit");
        }
        final Map<Double, Server> closestServers = new LinkedHashMap<>();
        for (ServerCandidate candidate : findClosestCandidates(lat, lon, Integer.MAX_VALUE, distanceUnit, serverList)) {
            closestServers.putIfAbsent(candidate.distance(), candidate.server());
            if (closestServers.size() == limit) {
                break;
            }
        }
        return closestServers;
    }

    public static List<ServerCandidate> findClosestCandidates(final double lat, final double lon, final int limit,
                                                              final DistanceUnit distanceUnit, final List<Server> serverList)
            throws MissingResultException {
        if (limit <= 0 || distanceUnit == null || serverList == null || serverList.isEmpty()) {
            throw new IllegalArgumentException();
        }
        final Set<Integer> ids = new HashSet<>();
        final List<ServerCandidate> candidates = new ArrayList<>();
        for (Server server : serverList) {
            if (server != null && server.getLat() != null && server.getLon() != null && isNewServer(server, ids)) {
                try {
                    final double distance = Util.calculateDistance(lat, lon, server.getLat(), server.getLon(), distanceUnit);
                    candidates.add(new ServerCandidate(server, distance));
                } catch (UnsupportedUnitException e) {
                    throw new IllegalArgumentException(e);
                }
            }
        }
        if (candidates.isEmpty()) {
            throw new MissingResultException("Empty list for closest servers");
        }
        return candidates.stream().sorted(Comparator.comparingDouble(ServerCandidate::distance)).limit(limit).toList();
    }

    private static boolean isNewServer(final Server server, final Set<Integer> ids) {
        if (server == null) {
            return false;
        }
        final Integer id = server.getId();
        return id == null || ids.add(id);
    }

}
