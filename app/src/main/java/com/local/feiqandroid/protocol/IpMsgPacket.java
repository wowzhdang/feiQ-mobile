package com.local.feiqandroid.protocol;

public final class IpMsgPacket {
    public final int version;
    public final long packetNo;
    public final String userName;
    public final String hostName;
    public final long commandNo;
    public final String additionalSection;

    public IpMsgPacket(int version, long packetNo, String userName, String hostName, long commandNo, String additionalSection) {
        this.version = version;
        this.packetNo = packetNo;
        this.userName = userName == null ? "" : userName;
        this.hostName = hostName == null ? "" : hostName;
        this.commandNo = commandNo;
        this.additionalSection = additionalSection == null ? "" : additionalSection;
    }

    public boolean isCommand(long command) {
        return (commandNo & 0x000000ffL) == command;
    }

    public boolean hasOption(long option) {
        return (commandNo & option) == option;
    }
}

