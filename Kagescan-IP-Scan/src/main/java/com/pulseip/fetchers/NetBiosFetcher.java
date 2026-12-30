package com.pulseip.fetchers;

import com.pulseip.engine.ScanConfig;
import com.pulseip.net.NetBiosClient;

import java.util.Optional;

public final class NetBiosFetcher implements Fetcher {

    @Override
    public String getId() {
        return FetcherRegistry.ID_NETBIOS;
    }

    @Override
    public String getI18nKey() {
        return "col.netbios";
    }

    @Override
    public String getFallbackName() {
        return "NetBIOS";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 100;
    }

    @Override
    public int getExecutionOrder() {

        return 40;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        if (context.isCancelled() || context.getIpAddress().isIpv6()) {
            return "";
        }
        Optional<NetBiosClient.NetBiosInfo> info = NetBiosClient.query(
                context.getIpAddress().toInetAddress(),
                Math.min(config.pingTimeoutMs(), 600)
        );
        if (info.isPresent()) {
            context.setNetBiosInfo(info.get());
            return info.get().toDisplayString();
        }
        return "";
    }
}

