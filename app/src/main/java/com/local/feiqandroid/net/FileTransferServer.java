package com.local.feiqandroid.net;

import com.local.feiqandroid.protocol.FileTransferCodec;
import com.local.feiqandroid.protocol.IpMsgCodec;
import com.local.feiqandroid.protocol.IpMsgConstants;
import com.local.feiqandroid.protocol.IpMsgPacket;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class FileTransferServer {
    public interface Logger {
        void log(String line);
    }

    private static final class OutgoingFile {
        final File file;
        final String displayName;

        OutgoingFile(File file, String displayName) {
            this.file = file;
            this.displayName = displayName;
        }
    }

    private final Map<String, OutgoingFile> outgoingFiles = new ConcurrentHashMap<>();
    private final Logger logger;
    private ServerSocket serverSocket;
    private Thread thread;
    private volatile boolean running;

    public FileTransferServer(Logger logger) {
        this.logger = logger;
    }

    public void start() throws IOException {
        if (running) {
            return;
        }
        serverSocket = new ServerSocket(IpMsgConstants.DEFAULT_PORT);
        running = true;
        thread = new Thread(this::acceptLoop, "ipmsg-file-tcp-server");
        thread.start();
        logger.log("监听 TCP " + IpMsgConstants.DEFAULT_PORT + "，可向电脑发送文件");
    }

    public void stop() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
    }

    public void register(long packetNo, String fileId, File file, String displayName) {
        OutgoingFile outgoingFile = new OutgoingFile(file, displayName);
        putKey(String.valueOf(packetNo), fileId, outgoingFile);
        putKey(Long.toHexString(packetNo), fileId, outgoingFile);
        putKey(Long.toHexString(packetNo).toUpperCase(), fileId, outgoingFile);
        logger.log("登记待发送文件 packetNo=" + packetNo + " hex=" + Long.toHexString(packetNo) + " fileId=" + fileId + " name=" + displayName);
    }

    private void acceptLoop() {
        while (running && serverSocket != null && !serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                Thread worker = new Thread(() -> handleSocket(socket), "ipmsg-file-send");
                worker.start();
            } catch (SocketException closed) {
                if (running) {
                    logger.log("TCP 文件监听异常：" + closed.getMessage());
                }
                return;
            } catch (IOException e) {
                logger.log("TCP 文件连接失败：" + e.getMessage());
            }
        }
    }

    private void handleSocket(Socket socket) {
        try (Socket closeable = socket) {
            closeable.setSoTimeout(8000);
            byte[] buffer = new byte[4096];
            int read = closeable.getInputStream().read(buffer);
            if (read <= 0) {
                return;
            }
            IpMsgPacket request = IpMsgCodec.decode(buffer, read);
            if (!request.isCommand(IpMsgConstants.IPMSG_GETFILEDATA)) {
                logger.log("收到非文件请求：" + request.commandNo);
                return;
            }
            String[] parts = request.additionalSection.split(":", 3);
            if (parts.length < 3) {
                logger.log("文件请求格式错误：" + request.additionalSection);
                return;
            }
            logger.log("收到文件请求：" + request.additionalSection);
            OutgoingFile outgoing = findOutgoing(parts[0], parts[1]);
            if (outgoing == null) {
                logger.log("找不到待发送文件：" + request.additionalSection);
                return;
            }
            long offset = parseHex(parts[2], 0L);
            sendFileBytes(closeable.getOutputStream(), outgoing, offset);
        } catch (Exception e) {
            logger.log("发送文件失败：" + e.getMessage());
        }
    }

    private void sendFileBytes(OutputStream outputStream, OutgoingFile outgoing, long offset) throws IOException {
        try (FileInputStream inputStream = new FileInputStream(outgoing.file)) {
            long skipped = 0;
            while (skipped < offset) {
                long now = inputStream.skip(offset - skipped);
                if (now <= 0) {
                    break;
                }
                skipped += now;
            }
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = inputStream.read(buffer)) >= 0) {
                outputStream.write(buffer, 0, read);
            }
            outputStream.flush();
            logger.log("电脑已下载：" + outgoing.displayName);
        }
    }

    private String key(String packetNo, String fileId) {
        return normalize(packetNo) + ":" + normalize(fileId);
    }

    private void putKey(String packetNo, String fileId, OutgoingFile outgoingFile) {
        outgoingFiles.put(key(packetNo, fileId), outgoingFile);
        outgoingFiles.put(key(packetNo, stripLeadingZeros(fileId)), outgoingFile);
    }

    private OutgoingFile findOutgoing(String packetNo, String fileId) {
        String[] packetCandidates = packetCandidates(packetNo);
        String[] fileCandidates = new String[]{fileId, stripLeadingZeros(fileId)};
        for (String packetCandidate : packetCandidates) {
            for (String fileCandidate : fileCandidates) {
                OutgoingFile outgoing = outgoingFiles.get(key(packetCandidate, fileCandidate));
                if (outgoing != null) {
                    return outgoing;
                }
            }
        }
        return null;
    }

    private String[] packetCandidates(String packetNo) {
        String raw = packetNo == null ? "" : packetNo;
        String lower = raw.toLowerCase();
        try {
            long asDecimal = Long.parseLong(raw);
            return new String[]{raw, lower, Long.toHexString(asDecimal), Long.toHexString(asDecimal).toUpperCase()};
        } catch (NumberFormatException ignored) {
        }
        try {
            long asHex = Long.parseLong(raw, 16);
            return new String[]{raw, lower, String.valueOf(asHex), Long.toHexString(asHex)};
        } catch (NumberFormatException ignored) {
        }
        return new String[]{raw, lower};
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase();
    }

    private String stripLeadingZeros(String value) {
        if (value == null) {
            return "";
        }
        String stripped = value.replaceFirst("^0+(?!$)", "");
        return stripped.isEmpty() ? "0" : stripped;
    }

    private long parseHex(String value, long fallback) {
        try {
            return Long.parseLong(value, 16);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
