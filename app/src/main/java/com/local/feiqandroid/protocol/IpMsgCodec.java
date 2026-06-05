package com.local.feiqandroid.protocol;

import java.nio.charset.Charset;

public final class IpMsgCodec {
    public static final Charset WIRE_CHARSET = Charset.forName("GBK");

    private IpMsgCodec() {
    }

    public static byte[] encode(IpMsgPacket packet) {
        String raw = packet.version
                + ":" + packet.packetNo
                + ":" + sanitize(packet.userName)
                + ":" + sanitize(packet.hostName)
                + ":" + packet.commandNo
                + ":" + packet.additionalSection;
        return raw.getBytes(WIRE_CHARSET);
    }

    public static IpMsgPacket decode(byte[] bytes, int length) {
        String raw = stripTrailingNuls(new String(bytes, 0, length, WIRE_CHARSET));
        String[] parts = raw.split(":", 6);
        if (parts.length < 6) {
            throw new IllegalArgumentException("Invalid IPMsg packet: " + raw);
        }
        return new IpMsgPacket(
                parseInt(parts[0], 1),
                parseLong(parts[1], 0L),
                parts[2],
                parts[3],
                parseLong(parts[4], 0L),
                parts[5]
        );
    }

    private static String sanitize(String value) {
        return value == null ? "" : value.replace(':', '_');
    }

    private static String stripTrailingNuls(String value) {
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '\0') {
            end--;
        }
        return end == value.length() ? value : value.substring(0, end);
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
