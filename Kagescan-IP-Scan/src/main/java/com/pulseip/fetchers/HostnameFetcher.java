package com.pulseip.fetchers;

import com.pulseip.engine.ScanConfig;

import java.net.InetAddress;

public final class HostnameFetcher implements Fetcher {

    @Override
    public String getId() {
        return FetcherRegistry.ID_HOSTNAME;
    }

    @Override
    public String getI18nKey() {
        return "col.hostname";
    }

    @Override
    public String getFallbackName() {
        return "Hostname";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 145;
    }

    @Override
    public int getExecutionOrder() {
        return 20;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        if (context.isCancelled()) {
            return "";
        }
        InetAddress addr = context.getIpAddress().toInetAddress();
        String ipStr = context.getIpAddress().getHostAddress();
        String canonical = addr.getCanonicalHostName();
        if (canonical != null && !canonical.isBlank() && !canonical.equals(ipStr)) {
            context.setHostname(canonical);
            return canonical;
        }
        return "[n/a]";
    }
}

