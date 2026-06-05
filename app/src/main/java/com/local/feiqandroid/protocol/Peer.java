package com.local.feiqandroid.protocol;

public final class Peer {
    public final String address;
    public final int port;
    public final String userName;
    public final String hostName;

    public Peer(String address, int port, String userName, String hostName) {
        this.address = address;
        this.port = port;
        this.userName = userName == null ? "" : userName;
        this.hostName = hostName == null ? "" : hostName;
    }

    public String key() {
        return address + ":" + port;
    }

    public String displayName() {
        String name = userName.isEmpty() ? "unknown" : userName;
        String host = hostName.isEmpty() ? "unknown" : hostName;
        return name + "@" + host + " (" + address + ")";
    }
}

