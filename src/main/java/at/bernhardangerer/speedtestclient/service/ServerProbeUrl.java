package at.bernhardangerer.speedtestclient.service;

import java.net.URI;

final class ServerProbeUrl {
    private ServerProbeUrl() {
    }

    static URI directory(final String serverUrl) {
        final URI uri = URI.create(serverUrl);
        if (uri.getHost() == null || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
            throw new IllegalArgumentException("Invalid speedtest server URL: " + serverUrl);
        }
        final String path = uri.getRawPath();
        final int lastSlash = path.lastIndexOf('/');
        final String lastSegment = path.substring(lastSlash + 1);
        final String directoryPath;
        if (lastSegment.contains(".") || "upload".equalsIgnoreCase(lastSegment)) {
            directoryPath = path.substring(0, lastSlash + 1);
        } else if (path.endsWith("/")) {
            directoryPath = path;
        } else {
            directoryPath = path + '/';
        }
        return URI.create(uri.getScheme() + "://" + uri.getRawAuthority() + directoryPath);
    }
}
