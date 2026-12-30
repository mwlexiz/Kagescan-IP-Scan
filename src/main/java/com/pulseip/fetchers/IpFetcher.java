package com.pulseip.fetchers;

import com.pulseip.engine.ScanConfig;

public final class IpFetcher implements Fetcher {

    @Override
    public String getId() {
        return FetcherRegistry.ID_IP;
    }

    @Override
    public String getI18nKey() {
        return "col.ip";
    }

    @Override
    public String getFallbackName() {
        return "IP Address";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 135;
    }

    @Override
    public int getExecutionOrder() {
        return 0;
    }

    @Override
    public boolean isRequired() {
        return true;
    }

    @Override
    public boolean runOnDeadHosts() {
        return true;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        return context.getIpAddress().getHostAddress();
    }
}

