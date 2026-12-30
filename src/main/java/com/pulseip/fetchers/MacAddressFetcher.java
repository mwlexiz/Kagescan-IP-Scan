package com.pulseip.fetchers;

import com.pulseip.engine.ScanConfig;
import com.pulseip.net.ArpCache;

public final class MacAddressFetcher implements Fetcher {

    private final ArpCache arpCache;

    public MacAddressFetcher(ArpCache arpCache) {
        this.arpCache = arpCache;
    }

    @Override
    public String getId() {
        return FetcherRegistry.ID_MAC;
    }

    @Override
    public String getI18nKey() {
        return "col.mac";
    }

    @Override
    public String getFallbackName() {
        return "MAC Address";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 135;
    }

    @Override
    public int getExecutionOrder() {

        return 45;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        if (context.isCancelled()) {
            return "";
        }
        String existing = context.getMacAddress();
        if (existing != null && !existing.isEmpty()) {
            return existing;
        }
        String mac = arpCache.lookupMac(context.getIpAddress().getHostAddress());
        if (!mac.isEmpty()) {
            context.setMacAddress(mac);
            return mac;
        }
        return "";
    }
}

