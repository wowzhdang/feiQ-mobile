package com.local.feiqandroid.protocol;

import java.util.ArrayList;
import java.util.List;

public final class FileTransferCodec {
    public static final class ReleaseFilesRequest {
        public final String packetNoText;
        public final long packetNo;
        public final String fileId;

        ReleaseFilesRequest(String packetNoText, long packetNo, String fileId) {
            this.packetNoText = packetNoText == null ? "" : packetNoText;
            this.packetNo = packetNo;
            this.fileId = fileId == null ? "" : fileId;
        }
    }

    private FileTransferCodec() {
    }

    public static String buildFileMessageSection(String message, List<FileAttachment> attachments) {
        StringBuilder builder = new StringBuilder();
        builder.append(message == null ? "" : message);
        builder.append('\0');
        for (FileAttachment attachment : attachments) {
            builder.append(attachment.fileId)
                    .append(':')
                    .append(escapeFileName(attachment.fileName))
                    .append(':')
                    .append(Long.toHexString(attachment.size))
                    .append(':')
                    .append(Long.toHexString(attachment.mtime))
                    .append(':')
                    .append(Long.toHexString(attachment.fileAttr))
                    .append(':')
                    .append(IpMsgConstants.FILELIST_SEPARATOR);
        }
        return builder.toString();
    }

    public static FileMessage parseFileMessageSection(String section) {
        int nul = section.indexOf('\0');
        if (nul < 0) {
            return new FileMessage(section, new ArrayList<>());
        }
        String message = section.substring(0, nul);
        String fileList = section.substring(nul + 1);
        List<FileAttachment> attachments = new ArrayList<>();
        String[] entries = fileList.split(String.valueOf(IpMsgConstants.FILELIST_SEPARATOR));
        for (String entry : entries) {
            if (entry.trim().isEmpty()) {
                continue;
            }
            FileAttachment attachment = parseAttachment(entry);
            if (attachment != null) {
                attachments.add(attachment);
            }
        }
        return new FileMessage(message, attachments);
    }

    public static String buildGetFileDataAdditional(long packetNo, String fileId, long offset) {
        return Long.toHexString(packetNo) + ":" + fileId + ":" + Long.toHexString(offset);
    }

    public static ReleaseFilesRequest parseReleaseFilesAdditional(String additional) {
        String raw = additional == null ? "" : additional.trim();
        String[] parts = raw.split(":", 3);
        String packetNoText = parts.length > 0 ? parts[0].trim() : "";
        String fileId = parts.length > 1 ? parts[1].trim() : "";
        boolean looksLikeFileSpecificRequest = raw.indexOf(':') >= 0;
        long packetNo = looksLikeFileSpecificRequest
                ? parseHexThenDecimal(packetNoText, 0L)
                : parseDecimalThenHex(packetNoText, 0L);
        return new ReleaseFilesRequest(packetNoText, packetNo, fileId);
    }

    private static FileAttachment parseAttachment(String entry) {
        List<String> parts = splitAttachment(entry);
        if (parts.size() < 5) {
            return null;
        }
        return new FileAttachment(
                parts.get(0),
                unescapeFileName(parts.get(1)),
                parseHex(parts.get(2), 0L),
                parseHex(parts.get(3), 0L),
                parseHex(parts.get(4), IpMsgConstants.IPMSG_FILE_REGULAR)
        );
    }

    private static List<String> splitAttachment(String entry) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < entry.length(); i++) {
            char ch = entry.charAt(i);
            if (ch == ':') {
                if (i + 1 < entry.length() && entry.charAt(i + 1) == ':') {
                    current.append(':');
                    i++;
                } else {
                    parts.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(ch);
            }
        }
        parts.add(current.toString());
        return parts;
    }

    private static String escapeFileName(String fileName) {
        return fileName.replace(":", "::");
    }

    private static String unescapeFileName(String fileName) {
        return fileName;
    }

    private static long parseHex(String value, long fallback) {
        try {
            return Long.parseLong(value, 16);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long parseHexThenDecimal(String value, long fallback) {
        try {
            return Long.parseLong(value, 16);
        } catch (NumberFormatException ignored) {
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long parseDecimalThenHex(String value, long fallback) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
        }
        try {
            return Long.parseLong(value, 16);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
