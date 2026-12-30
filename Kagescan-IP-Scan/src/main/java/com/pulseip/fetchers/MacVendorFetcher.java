package com.pulseip.fetchers;

import com.pulseip.engine.ScanConfig;
import com.pulseip.net.ArpCache;
import com.pulseip.net.OuiDatabase;

public final class MacVendorFetcher implements Fetcher {

    private final ArpCache arpCache;
    private final OuiDatabase ouiDatabase;

    public MacVendorFetcher(ArpCache arpCache, OuiDatabase ouiDatabase) {
        this.arpCache = arpCache;
        this.ouiDatabase = ouiDatabase;
    }

    @Override
    public String getId() {
        return FetcherRegistry.ID_VENDOR;
    }

    @Override
    public String getI18nKey() {
        return "col.vendor";
    }

    @Override
    public String getFallbackName() {
        return "MAC Vendor";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 165;
    }

    @Override
    public int getExecutionOrder() {
        return 50;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        if (context.isCancelled()) {
            return "";
        }
        String mac = context.getMacAddress();
        if (mac == null || mac.isEmpty()) {
            mac = arpCache.lookupMac(context.getIpAddress().getHostAddress());
            if (!mac.isEmpty()) {
                context.setMacAddress(mac);
            }
        }
        if (mac.isEmpty()) {
            return "";
        }
        String vendor = ouiDatabase.lookupVendor(mac);
        context.setMacVendor(vendor);
        return vendor;
    }
}

