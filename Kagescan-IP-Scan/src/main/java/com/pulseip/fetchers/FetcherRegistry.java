package com.pulseip.fetchers;

import com.pulseip.detection.HostDetector;
import com.pulseip.net.ArpCache;
import com.pulseip.net.OuiDatabase;
import com.pulseip.ports.TcpPortScanner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class FetcherRegistry {

    public static final String ID_IP = "ip";
    public static final String ID_PING = "ping";
    public static final String ID_HOSTNAME = "hostname";
    public static final String ID_PORTS = "ports";
    public static final String ID_MAC = "mac";
    public static final String ID_VENDOR = "vendor";
    public static final String ID_DNS = "dns";
    public static final String ID_NETBIOS = "netbios";
    public static final String ID_INFO = "info";

    private final Map<String, Fetcher> fetchers = new LinkedHashMap<>();

    public FetcherRegistry(
            HostDetector hostDetector,
            TcpPortScanner portScanner,
            ArpCache arpCache,
            OuiDatabase ouiDatabase
    ) {
        register(new IpFetcher());
        register(new PingFetcher(hostDetector));
        register(new HostnameFetcher());
        register(new PortsFetcher(portScanner));
        register(new MacAddressFetcher(arpCache));
        register(new MacVendorFetcher(arpCache, ouiDatabase));
        register(new DnsFetcher());
        register(new NetBiosFetcher());
        register(new AdditionalInfoFetcher());
    }

    public void register(Fetcher fetcher) {
        fetchers.put(fetcher.getId(), fetcher);
    }

    public Optional<Fetcher> get(String id) {
        return Optional.ofNullable(fetchers.get(id));
    }

    public List<Fetcher> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(fetchers.values()));
    }

    public List<String> getDefaultFetcherIds() {
        return List.of(
                ID_IP,
                ID_PING,
                ID_HOSTNAME,
                ID_PORTS,
                ID_MAC,
                ID_VENDOR,
                ID_DNS,
                ID_NETBIOS,
                ID_INFO
        );
    }

    public List<Fetcher> resolveExecutionOrder(List<String> enabledIds) {
        List<Fetcher> active = new ArrayList<>();
        for (Fetcher f : fetchers.values()) {
            if (f.isRequired() || enabledIds.contains(f.getId())) {
                active.add(f);
            }
        }
        active.sort((a, b) -> Integer.compare(a.getExecutionOrder(), b.getExecutionOrder()));
        return active;
    }
}

