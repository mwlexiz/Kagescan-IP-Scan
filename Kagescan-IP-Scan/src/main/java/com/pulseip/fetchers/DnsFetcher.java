package com.pulseip.fetchers;

import com.pulseip.engine.ScanConfig;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.stream.Collectors;

public final class DnsFetcher implements Fetcher {

    @Override
    public String getId() {
        return FetcherRegistry.ID_DNS;
    }

    @Override
    public String getI18nKey() {
        return "col.dns";
    }

    @Override
    public String getFallbackName() {
        return "DNS";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 115;
    }

    @Override
    public int getExecutionOrder() {
        return 55;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        if (context.isCancelled()) {
            return "";
        }
        String host = context.getHostname();
        String ipStr = context.getIpAddress().getHostAddress();
        if (host == null || host.isEmpty()) {
            String canonical = context.getIpAddress().toInetAddress().getCanonicalHostName();
            if (canonical != null && !canonical.equals(ipStr)) {
                host = canonical;
                context.setHostname(canonical);
            }
        }
        if (host == null || host.isEmpty()) {
            return "";
        }
        try {
            InetAddress[] forward = InetAddress.getAllByName(host);
            boolean forwardMatches = Arrays.stream(forward)
                    .anyMatch(a -> a.getHostAddress().equals(ipStr));
            String resolvedIps = Arrays.stream(forward)
                    .map(InetAddress::getHostAddress)
                    .distinct()
                    .limit(3)
                    .collect(Collectors.joining(", "));
            return "PTR=" + host + (forwardMatches ? " [FCrDNS OK]" : " -> " + resolvedIps);
        } catch (UnknownHostException e) {
            return "PTR=" + host;
        }
    }
}

