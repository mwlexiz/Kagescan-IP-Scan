package com.pulseip.engine;

import com.pulseip.results.HostResult;

public interface ScanListener {

    default void onStateChanged(ScanState newState) {
    }

    default void onHostScanned(HostResult result) {
    }

    default void onProgress(ScanProgress progress) {
    }

    default void onError(String message, Throwable cause) {
    }
}

