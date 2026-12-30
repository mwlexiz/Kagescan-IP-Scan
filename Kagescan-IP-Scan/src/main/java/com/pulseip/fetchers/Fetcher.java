package com.pulseip.fetchers;

import com.pulseip.engine.ScanConfig;

public interface Fetcher {

    String getId();

    String getI18nKey();

    String getFallbackName();

    int getDefaultColumnWidth();

    default int getExecutionOrder() {
        return 50;
    }

    default boolean isRequired() {
        return false;
    }

    default boolean runOnDeadHosts() {
        return false;
    }

    String fetch(HostContext context, ScanConfig config);
}

