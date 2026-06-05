package com.local.feiqandroid.net;

import android.content.Context;
import android.net.DhcpInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Environment;
import android.util.Log;

import com.local.feiqandroid.protocol.IpMsgCodec;
import com.local.feiqandroid.protocol.IpMsgConstants;
import com.local.feiqandroid.protocol.FileAttachment;
import com.local.feiqandroid.protocol.FileMessage;
import com.local.feiqandroid.protocol.FileTransferCodec;
import com.local.feiqandroid.protocol.IpMsgPacket;
import com.local.feiqandroid.protocol.Peer;

import java.io.File;
import java.io.FileWriter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class LanNode {
    public interface Listener {
        void onPeerListChanged(List<Peer> peers);

        void onMessage(Peer peer, String message);

        void onFileSaved(Peer peer, String fileName, String path);

        void onFileOffered(Peer peer, String fileName, long size);

        void onFileFailed(Peer peer, String fileName, String error);

        void onFileSendFailed(Peer peer, String fileName, String error);

        void onLog(String line);
    }

    private static final class SentFileOffer {
        final String peerAddress;
        final long packetNo;
        final String fileId;
        final String displayName;

        SentFileOffer(String peerAddress, long packetNo, String fileId, String displayName) {
            this.peerAddress = peerAddress == null ? "" : peerAddress;
            this.packetNo = packetNo;
            this.fileId = fileId == null ? "" : fileId;
            this.displayName = displayName == null ? "" : displayName;
        }
    }

    private final Context context;
    private final Listener listener;
    private final String userName;
    private final String hostName;
    private final AtomicLong packetCounter = new AtomicLong(System.currentTimeMillis() / 1000L);
    private final AtomicInteger fileCounter = new AtomicInteger(0);
    private final Map<String, Peer> peers = new LinkedHashMap<>();
    private final Map<String, SentFileOffer> sentFileOffers = new LinkedHashMap<>();
    private final Set<String> localAddresses = new HashSet<>();
    private final Set<String> activeDownloads = new HashSet<>();

    private DatagramSocket socket;
    private FileTransferServer fileTransferServer;
    private Thread receiveThread;
    private volatile boolean running;
    private WifiManager.MulticastLock multicastLock;

    public LanNode(Context context, String userName, Listener listener) {
        this.context = context.getApplicationContext();
        this.userName = userName;
        this.hostName = sanitizeHostName(Build.MODEL == null ? "android" : Build.MODEL);
        this.listener = listener;
    }

    public void start() throws SocketException {
        if (running) {
            return;
        }
        acquireMulticastLock();
        refreshLocalAddresses();
        socket = new DatagramSocket(null);
        socket.setReuseAddress(false);
        socket.setBroadcast(true);
        socket.bind(new InetSocketAddress(IpMsgConstants.DEFAULT_PORT));
        try {
            fileTransferServer = new FileTransferServer(this::log);
            fileTransferServer.start();
        } catch (IOException e) {
            log("TCP 文件服务启动失败，仍可收发文字：" + e.getMessage());
        }
        running = true;
        receiveThread = new Thread(this::receiveLoop, "ipmsg-udp-receiver");
        receiveThread.start();
        log("监听 UDP " + IpMsgConstants.DEFAULT_PORT + "，手机名：" + userName + "@" + hostName);
        broadcastEntry();
    }

    public void stop() {
        running = false;
        try {
            broadcastExit();
        } catch (Exception ignored) {
        }
        if (socket != null) {
            socket.close();
            socket = null;
        }
        if (fileTransferServer != null) {
            fileTransferServer.stop();
            fileTransferServer = null;
        }
        if (multicastLock != null && multicastLock.isHeld()) {
            multicastLock.release();
        }
    }

    public void broadcastEntry() {
        if (Thread.currentThread() != null) {
            runNetwork("ipmsg-broadcast-entry", () -> {
                IpMsgPacket asyncPacket = new IpMsgPacket(1, nextPacketNo(), userName, hostName, IpMsgConstants.IPMSG_BR_ENTRY, userName);
                for (InetAddress address : broadcastAddresses()) {
                    sendPacket(asyncPacket, address, IpMsgConstants.DEFAULT_PORT);
                }
                log("Entry broadcast sent");
            });
            return;
        }
        IpMsgPacket packet = new IpMsgPacket(1, nextPacketNo(), userName, hostName, IpMsgConstants.IPMSG_BR_ENTRY, userName);
        for (InetAddress address : broadcastAddresses()) {
            sendPacket(packet, address, IpMsgConstants.DEFAULT_PORT);
        }
        log("已广播上线");
    }

    public void sendMessage(Peer peer, String message) {
        if (Thread.currentThread() != null) {
            long asyncCommand = IpMsgConstants.IPMSG_SENDMSG | IpMsgConstants.IPMSG_SENDCHECKOPT;
            IpMsgPacket asyncPacket = new IpMsgPacket(1, nextPacketNo(), userName, hostName, asyncCommand, message);
            runNetwork("ipmsg-send-message", () -> {
                try {
                    sendPacket(asyncPacket, InetAddress.getByName(peer.address), peer.port);
                    log("Sent message to " + peer.displayName() + ": " + message);
                } catch (UnknownHostException e) {
                    log("Send message failed: " + e.getMessage());
                }
            });
            return;
        }
        long command = IpMsgConstants.IPMSG_SENDMSG | IpMsgConstants.IPMSG_SENDCHECKOPT;
        IpMsgPacket packet = new IpMsgPacket(1, nextPacketNo(), userName, hostName, command, message);
        try {
            sendPacket(packet, InetAddress.getByName(peer.address), peer.port);
            log("发给 " + peer.displayName() + "：" + message);
        } catch (UnknownHostException e) {
            log("发送失败：" + e.getMessage());
        }
    }

    public void sendFile(Peer peer, File file, String displayName, String note) {
        if (fileTransferServer == null) {
            log("无法发送文件：TCP 文件服务未启动");
            return;
        }
        if (Thread.currentThread() != null) {
            long asyncPacketNo = nextPacketNo();
            String asyncFileId = Integer.toHexString(fileCounter.getAndIncrement());
            FileAttachment asyncAttachment = new FileAttachment(
                    asyncFileId,
                    displayName,
                    file.length(),
                    file.lastModified() / 1000L,
                    IpMsgConstants.IPMSG_FILE_REGULAR
            );
            fileTransferServer.register(asyncPacketNo, asyncFileId, file, displayName);
            registerSentFileOffer(peer, asyncPacketNo, asyncFileId, displayName);
            String asyncSection = FileTransferCodec.buildFileMessageSection(note, Collections.singletonList(asyncAttachment));
            long asyncCommand = IpMsgConstants.IPMSG_SENDMSG | IpMsgConstants.IPMSG_SENDCHECKOPT | IpMsgConstants.IPMSG_FILEATTACHOPT;
            IpMsgPacket asyncPacket = new IpMsgPacket(1, asyncPacketNo, userName, hostName, asyncCommand, asyncSection);
            runNetwork("ipmsg-send-file-notice", () -> {
                try {
                    sendPacket(asyncPacket, InetAddress.getByName(peer.address), peer.port);
                    log("Sent file notice to " + peer.displayName() + ": " + displayName);
                } catch (UnknownHostException e) {
                    log("Send file notice failed: " + e.getMessage());
                }
            });
            return;
        }
        long packetNo = nextPacketNo();
        String fileId = Integer.toHexString(fileCounter.getAndIncrement());
        FileAttachment attachment = new FileAttachment(
                fileId,
                displayName,
                file.length(),
                file.lastModified() / 1000L,
                IpMsgConstants.IPMSG_FILE_REGULAR
        );
        fileTransferServer.register(packetNo, fileId, file, displayName);
        registerSentFileOffer(peer, packetNo, fileId, displayName);
        String section = FileTransferCodec.buildFileMessageSection(note, Collections.singletonList(attachment));
        long command = IpMsgConstants.IPMSG_SENDMSG | IpMsgConstants.IPMSG_SENDCHECKOPT | IpMsgConstants.IPMSG_FILEATTACHOPT;
        IpMsgPacket packet = new IpMsgPacket(1, packetNo, userName, hostName, command, section);
        try {
            sendPacket(packet, InetAddress.getByName(peer.address), peer.port);
            log("已向 " + peer.displayName() + " 提供文件：" + displayName);
        } catch (UnknownHostException e) {
            log("发送文件通知失败：" + e.getMessage());
        }
    }

    public List<Peer> peers() {
        synchronized (peers) {
            return new ArrayList<>(peers.values());
        }
    }

    private void registerSentFileOffer(Peer peer, long packetNo, String fileId, String displayName) {
        SentFileOffer offer = new SentFileOffer(peer.address, packetNo, fileId, displayName);
        synchronized (sentFileOffers) {
            for (String packetCandidate : packetCandidates(String.valueOf(packetNo), packetNo)) {
                putSentFileOfferAlias(peer.address, packetCandidate, fileId, offer);
            }
        }
        log("登记待确认发送文件 peer=" + peer.address + " packetNo=" + packetNo + " hex=" + Long.toHexString(packetNo) + " fileId=" + fileId + " name=" + displayName);
    }

    private void putSentFileOfferAlias(String address, String packetNo, String fileId, SentFileOffer offer) {
        sentFileOffers.put(sentOfferKey(address, packetNo, fileId), offer);
        sentFileOffers.put(sentOfferKey(address, packetNo, stripLeadingZeros(fileId)), offer);
    }

    private void handleReleaseFiles(Peer peer, String additionalSection) {
        FileTransferCodec.ReleaseFilesRequest request = FileTransferCodec.parseReleaseFilesAdditional(additionalSection);
        Set<SentFileOffer> released = findSentFileOffers(peer.address, request);
        if (released.isEmpty()) {
            log("收到文件释放/拒收通知，但未匹配到待发送文件：" + additionalSection + " from " + peer.displayName());
            return;
        }
        synchronized (sentFileOffers) {
            sentFileOffers.entrySet().removeIf(entry -> released.contains(entry.getValue()));
        }
        for (SentFileOffer offer : released) {
            String reason = "对方拒收或取消接收";
            log("对方释放/拒收文件：" + offer.displayName + " packetNo=" + offer.packetNo + " fileId=" + offer.fileId);
            listener.onFileSendFailed(peer, offer.displayName, reason);
        }
    }

    private Set<SentFileOffer> findSentFileOffers(String address, FileTransferCodec.ReleaseFilesRequest request) {
        Set<SentFileOffer> matches = new HashSet<>();
        synchronized (sentFileOffers) {
            for (String packetCandidate : packetCandidates(request.packetNoText, request.packetNo)) {
                if (request.fileId.isEmpty()) {
                    String prefix = sentOfferKeyPrefix(address, packetCandidate);
                    for (Map.Entry<String, SentFileOffer> entry : sentFileOffers.entrySet()) {
                        if (entry.getKey().startsWith(prefix)) {
                            matches.add(entry.getValue());
                        }
                    }
                } else {
                    SentFileOffer exact = sentFileOffers.get(sentOfferKey(address, packetCandidate, request.fileId));
                    if (exact != null) {
                        matches.add(exact);
                    }
                    SentFileOffer stripped = sentFileOffers.get(sentOfferKey(address, packetCandidate, stripLeadingZeros(request.fileId)));
                    if (stripped != null) {
                        matches.add(stripped);
                    }
                }
            }
        }
        return matches;
    }

    private String sentOfferKey(String address, String packetNo, String fileId) {
        return normalize(address) + ":" + normalize(packetNo) + ":" + normalize(fileId);
    }

    private String sentOfferKeyPrefix(String address, String packetNo) {
        return normalize(address) + ":" + normalize(packetNo) + ":";
    }

    private String[] packetCandidates(String rawPacketNo, long parsedPacketNo) {
        Set<String> values = new HashSet<>();
        if (rawPacketNo != null && !rawPacketNo.trim().isEmpty()) {
            String raw = rawPacketNo.trim();
            values.add(raw);
            values.add(raw.toLowerCase());
            values.add(raw.toUpperCase());
        }
        if (parsedPacketNo > 0) {
            values.add(String.valueOf(parsedPacketNo));
            values.add(Long.toHexString(parsedPacketNo));
            values.add(Long.toHexString(parsedPacketNo).toUpperCase());
        }
        return values.toArray(new String[0]);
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

    private void receiveLoop() {
        byte[] buffer = new byte[8192];
        while (running && socket != null && !socket.isClosed()) {
            try {
                DatagramPacket datagram = new DatagramPacket(buffer, buffer.length);
                socket.receive(datagram);
                handleDatagram(datagram);
            } catch (SocketException closed) {
                if (running) {
                    log("UDP 监听异常：" + closed.getMessage());
                }
                return;
            } catch (Exception e) {
                log("收包失败：" + e.getMessage());
            }
        }
    }

    private void handleDatagram(DatagramPacket datagram) {
        log("UDP from " + datagram.getAddress().getHostAddress() + ":" + datagram.getPort() + " len=" + datagram.getLength());
        IpMsgPacket packet = IpMsgCodec.decode(datagram.getData(), datagram.getLength());
        log("UDP packet command=" + packet.commandNo + " user=" + packet.userName + " host=" + packet.hostName);
        String address = datagram.getAddress().getHostAddress();
        if (isSelfPacket(address, packet)) {
            log("忽略本机回环包 command=" + packet.commandNo);
            return;
        }
        Peer peer = new Peer(address, datagram.getPort() > 0 ? datagram.getPort() : IpMsgConstants.DEFAULT_PORT, packet.userName, packet.hostName);

        if (packet.isCommand(IpMsgConstants.IPMSG_BR_ENTRY) || packet.isCommand(IpMsgConstants.IPMSG_ANSENTRY)) {
            rememberPeer(peer);
            if (packet.isCommand(IpMsgConstants.IPMSG_BR_ENTRY)) {
                sendAnswerEntry(datagram.getAddress());
            }
            return;
        }

        if (packet.isCommand(IpMsgConstants.IPMSG_BR_EXIT)) {
            removePeer(peer);
            return;
        }

        if (packet.isCommand(IpMsgConstants.IPMSG_RELEASEFILES)) {
            rememberPeer(peer);
            handleReleaseFiles(peer, packet.additionalSection);
            return;
        }

        if (packet.isCommand(IpMsgConstants.IPMSG_SENDMSG)) {
            rememberPeer(peer);
            log("收到 SENDMSG from " + peer.displayName() + " options=" + (packet.commandNo & ~0x000000ffL));
            if (packet.hasOption(IpMsgConstants.IPMSG_SENDCHECKOPT)) {
                sendAck(datagram.getAddress(), packet.packetNo);
            }
            if (packet.hasOption(IpMsgConstants.IPMSG_FILEATTACHOPT)) {
                FileMessage fileMessage = FileTransferCodec.parseFileMessageSection(packet.additionalSection);
                log("收到文件通知：" + fileMessage.attachments.size() + " 个附件，备注长度=" + fileMessage.message.length());
                if (!fileMessage.message.isEmpty()) {
                    listener.onMessage(peer, fileMessage.message);
                }
                for (FileAttachment attachment : fileMessage.attachments) {
                    log("准备下载：" + attachment.fileName + " size=" + attachment.size + " fileId=" + attachment.fileId);
                    listener.onFileOffered(peer, attachment.fileName, attachment.size);
                    downloadFile(peer, packet.packetNo, attachment);
                }
            } else {
                log("收到文字长度=" + packet.additionalSection.length());
                String cleanText = cleanIncomingText(packet.additionalSection);
                if (cleanText.isEmpty()) {
                    log("忽略飞Q文件元数据文本：" + packet.additionalSection);
                    return;
                }
                listener.onMessage(peer, cleanText);
            }
        }
    }

    private void downloadFile(Peer peer, long packetNo, FileAttachment attachment) {
        String downloadKey = peer.address + ":" + packetNo + ":" + attachment.fileId;
        synchronized (activeDownloads) {
            if (!activeDownloads.add(downloadKey)) {
                log("忽略重复文件下载：" + downloadKey);
                return;
            }
        }
        Thread thread = new Thread(() -> {
            File downloadDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (downloadDir == null) {
                downloadDir = context.getFilesDir();
            }
            if (!downloadDir.exists() && !downloadDir.mkdirs()) {
                log("无法创建下载目录：" + downloadDir);
                return;
            }
            File target = uniqueFile(downloadDir, safeName(attachment.fileName));
            File partial = new File(target.getAbsolutePath() + ".part");
            try (Socket tcp = new Socket(peer.address, IpMsgConstants.DEFAULT_PORT);
                 FileOutputStream output = new FileOutputStream(partial)) {
                tcp.setSoTimeout(30000);
                IpMsgPacket request = new IpMsgPacket(
                        1,
                        nextPacketNo(),
                        userName,
                        hostName,
                        IpMsgConstants.IPMSG_GETFILEDATA,
                        FileTransferCodec.buildGetFileDataAdditional(packetNo, attachment.fileId, 0L)
                );
                log("请求下载文件：" + request.additionalSection + " from " + peer.address + ":" + IpMsgConstants.DEFAULT_PORT);
                tcp.getOutputStream().write(IpMsgCodec.encode(request));
                tcp.getOutputStream().flush();

                InputStream input = tcp.getInputStream();
                byte[] buffer = new byte[64 * 1024];
                long remaining = attachment.size;
                while (remaining > 0) {
                    int read = input.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                    if (read < 0) {
                        break;
                    }
                    output.write(buffer, 0, read);
                    remaining -= read;
                }
                output.flush();
                if (remaining != 0) {
                    throw new IOException("Incomplete file, remaining " + remaining + " bytes");
                }
                if (!partial.renameTo(target)) {
                    throw new IOException("Cannot save file: " + target.getAbsolutePath());
                }
                log("File saved: " + target.getAbsolutePath());
                listener.onFileSaved(peer, attachment.fileName, target.getAbsolutePath());
            } catch (Exception e) {
                if (partial.exists() && !partial.delete()) {
                    log("Cannot delete partial file: " + partial.getAbsolutePath());
                }
                log("下载文件失败 " + attachment.fileName + "：" + e.getMessage());
                listener.onFileFailed(peer, attachment.fileName, e.getMessage());
            } finally {
                synchronized (activeDownloads) {
                    activeDownloads.remove(downloadKey);
                }
            }
        }, "ipmsg-file-download");
        thread.start();
    }

    private boolean looksLikeFileMetadata(String text) {
        if (text == null) {
            return false;
        }
        return text.matches("^\\s*\\d+\\s+\\d+:.+:[0-9a-fA-F]+:[0-9a-fA-F]+:[0-9a-fA-F]+:.*$")
                || text.matches("^\\s*\\d+:.+:[0-9a-fA-F]+:[0-9a-fA-F]+:[0-9a-fA-F]+:.*$");
    }

    private String cleanIncomingText(String text) {
        if (text == null) {
            return "";
        }
        String cleaned = text;
        int nul = cleaned.indexOf('\0');
        if (nul >= 0) {
            cleaned = cleaned.substring(0, nul);
        }
        cleaned = cleaned.replaceAll("\\s+\\d+:.+:[0-9a-fA-F]+:[0-9a-fA-F]+:[0-9a-fA-F]+:.*$", "");
        cleaned = cleaned.trim();
        return looksLikeFileMetadata(cleaned) ? "" : cleaned;
    }

    private void rememberPeer(Peer peer) {
        synchronized (peers) {
            peers.put(peer.key(), peer);
            listener.onPeerListChanged(new ArrayList<>(peers.values()));
        }
        log("发现：" + peer.displayName());
    }

    private void removePeer(Peer peer) {
        synchronized (peers) {
            peers.remove(peer.key());
            listener.onPeerListChanged(new ArrayList<>(peers.values()));
        }
        log("离线：" + peer.displayName());
    }

    private void sendAnswerEntry(InetAddress address) {
        IpMsgPacket packet = new IpMsgPacket(1, nextPacketNo(), userName, hostName, IpMsgConstants.IPMSG_ANSENTRY, userName);
        sendPacket(packet, address, IpMsgConstants.DEFAULT_PORT);
    }

    private void sendAck(InetAddress address, long sourcePacketNo) {
        IpMsgPacket packet = new IpMsgPacket(1, nextPacketNo(), userName, hostName, IpMsgConstants.IPMSG_RECVMSG, String.valueOf(sourcePacketNo));
        sendPacket(packet, address, IpMsgConstants.DEFAULT_PORT);
    }

    private void broadcastExit() {
        IpMsgPacket packet = new IpMsgPacket(1, nextPacketNo(), userName, hostName, IpMsgConstants.IPMSG_BR_EXIT, userName);
        for (InetAddress address : broadcastAddresses()) {
            sendPacket(packet, address, IpMsgConstants.DEFAULT_PORT);
        }
    }

    private void sendPacket(IpMsgPacket packet, InetAddress address, int port) {
        if (socket == null || socket.isClosed()) {
            return;
        }
        byte[] bytes = IpMsgCodec.encode(packet);
        DatagramPacket datagram = new DatagramPacket(bytes, bytes.length, address, port);
        try {
            socket.send(datagram);
        } catch (IOException e) {
            log("发送 UDP 失败：" + e.getMessage());
        }
    }

    private void runNetwork(String threadName, Runnable task) {
        new Thread(task, threadName).start();
    }

    private List<InetAddress> broadcastAddresses() {
        List<InetAddress> addresses = new ArrayList<>();
        try {
            WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifiManager != null) {
                DhcpInfo dhcpInfo = wifiManager.getDhcpInfo();
                if (dhcpInfo != null && dhcpInfo.ipAddress != 0 && dhcpInfo.netmask != 0) {
                    int broadcast = (dhcpInfo.ipAddress & dhcpInfo.netmask) | ~dhcpInfo.netmask;
                    addresses.add(intToInetAddress(broadcast));
                }
            }
        } catch (Exception e) {
            log("计算广播地址失败：" + e.getMessage());
        }
        try {
            addresses.add(InetAddress.getByName("255.255.255.255"));
        } catch (UnknownHostException ignored) {
        }
        return addresses;
    }

    private InetAddress intToInetAddress(int value) throws UnknownHostException {
        byte[] bytes = new byte[]{
                (byte) (value & 0xff),
                (byte) ((value >> 8) & 0xff),
                (byte) ((value >> 16) & 0xff),
                (byte) ((value >> 24) & 0xff)
        };
        return InetAddress.getByAddress(bytes);
    }

    private long nextPacketNo() {
        return packetCounter.incrementAndGet();
    }

    private void acquireMulticastLock() {
        try {
            WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) {
                return;
            }
            multicastLock = wifiManager.createMulticastLock("feiq-android-lan");
            multicastLock.setReferenceCounted(false);
            multicastLock.acquire();
        } catch (Exception e) {
            log("MulticastLock 获取失败：" + e.getMessage());
        }
    }

    private void log(String line) {
        Log.i("FeiQAndroidLan", line);
        try (FileWriter writer = new FileWriter(new File(context.getFilesDir(), "debug.log"), true)) {
            writer.write(System.currentTimeMillis() + " " + line + "\n");
        } catch (IOException ignored) {
        }
        listener.onLog(line);
    }

    private void refreshLocalAddresses() {
        synchronized (localAddresses) {
            localAddresses.clear();
            try {
                Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
                while (interfaces != null && interfaces.hasMoreElements()) {
                    NetworkInterface networkInterface = interfaces.nextElement();
                    Enumeration<InetAddress> addresses = networkInterface.getInetAddresses();
                    while (addresses.hasMoreElements()) {
                        InetAddress address = addresses.nextElement();
                        if (!address.isLoopbackAddress()) {
                            localAddresses.add(address.getHostAddress());
                        }
                    }
                }
            } catch (Exception e) {
                log("读取本机地址失败：" + e.getMessage());
            }
        }
    }

    private boolean isSelfPacket(String address, IpMsgPacket packet) {
        synchronized (localAddresses) {
            return localAddresses.contains(address)
                    && userName.equals(packet.userName)
                    && hostName.equals(packet.hostName);
        }
    }

    private File uniqueFile(File folder, String name) {
        File candidate = new File(folder, name);
        if (!candidate.exists()) {
            return candidate;
        }
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String suffix = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; i < 10000; i++) {
            candidate = new File(folder, stem + " (" + i + ")" + suffix);
            if (!candidate.exists()) {
                return candidate;
            }
        }
        return new File(folder, System.currentTimeMillis() + "-" + name);
    }

    private String safeName(String value) {
        String name = value == null ? "file.bin" : value.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        return name.isEmpty() ? "file.bin" : name;
    }

    private String sanitizeHostName(String value) {
        return value.replace(':', '_').replace(' ', '_');
    }
}
