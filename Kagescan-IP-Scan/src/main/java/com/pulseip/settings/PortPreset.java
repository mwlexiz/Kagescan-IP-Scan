package com.pulseip.settings;

public final class PortPreset {

    public String name;
    public String portsExpression;

    public PortPreset() {
    }

    public PortPreset(String name, String portsExpression) {
        this.name = name;
        this.portsExpression = portsExpression;
    }
}

