package at.bernhardangerer.speedtestclient.model;

/**
 * A server and its distance from the client in the requested distance unit.
 */
public record ServerCandidate(Server server, double distance) {
}
