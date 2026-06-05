import com.local.feiqandroid.protocol.IpMsgCodec;
import com.local.feiqandroid.protocol.IpMsgConstants;
import com.local.feiqandroid.protocol.FileAttachment;
import com.local.feiqandroid.protocol.FileMessage;
import com.local.feiqandroid.protocol.FileTransferCodec;
import com.local.feiqandroid.protocol.IpMsgPacket;
import com.local.feiqandroid.protocol.Peer;

import java.util.Collections;

public final class ProtocolSelfTest {
    public static void main(String[] args) throws Exception {
        testEncodeDecodeSendMessage();
        testDecodePresencePacket();
        testPeerDisplayName();
        testBuildAndParseFileAttachmentSection();
        testBuildGetFileDataRequest();
        testParseReleaseFilesAdditional();
        System.out.println("ProtocolSelfTest OK");
    }

    private static void testEncodeDecodeSendMessage() throws Exception {
        long command = IpMsgConstants.IPMSG_SENDMSG | IpMsgConstants.IPMSG_SENDCHECKOPT;
        IpMsgPacket packet = new IpMsgPacket(1, 12345L, "Android手机", "android-host", command, "你好 FeiQ");

        byte[] encoded = IpMsgCodec.encode(packet);
        IpMsgPacket decoded = IpMsgCodec.decode(encoded, encoded.length);

        assertEquals(1, decoded.version, "version");
        assertEquals(12345L, decoded.packetNo, "packetNo");
        assertEquals("Android手机", decoded.userName, "userName");
        assertEquals("android-host", decoded.hostName, "hostName");
        assertEquals(command, decoded.commandNo, "commandNo");
        assertEquals("你好 FeiQ", decoded.additionalSection, "message");
    }

    private static void testDecodePresencePacket() throws Exception {
        String raw = "1:99:PC-A:DESKTOP-A:" + IpMsgConstants.IPMSG_BR_ENTRY + ":PC-A";

        IpMsgPacket packet = IpMsgCodec.decode(raw.getBytes(IpMsgCodec.WIRE_CHARSET), raw.getBytes(IpMsgCodec.WIRE_CHARSET).length);

        assertEquals(true, packet.isCommand(IpMsgConstants.IPMSG_BR_ENTRY), "is BR_ENTRY");
        assertEquals("PC-A", packet.userName, "presence user");
    }

    private static void testPeerDisplayName() {
        Peer peer = new Peer("192.168.1.10", 2425, "PC-A", "DESKTOP-A");
        assertEquals("PC-A@DESKTOP-A (192.168.1.10)", peer.displayName(), "display name");
    }

    private static void testBuildAndParseFileAttachmentSection() {
        FileAttachment attachment = new FileAttachment("0", "a:b.txt", 12L, 0x65L, IpMsgConstants.IPMSG_FILE_REGULAR);

        String section = FileTransferCodec.buildFileMessageSection("文件来了", Collections.singletonList(attachment));
        FileMessage parsed = FileTransferCodec.parseFileMessageSection(section);

        assertEquals("文件来了", parsed.message, "file message");
        assertEquals(1, parsed.attachments.size(), "attachment count");
        assertEquals("0", parsed.attachments.get(0).fileId, "fileId");
        assertEquals("a:b.txt", parsed.attachments.get(0).fileName, "fileName");
        assertEquals(12L, parsed.attachments.get(0).size, "size");
        assertEquals(0x65L, parsed.attachments.get(0).mtime, "mtime");
        assertEquals(IpMsgConstants.IPMSG_FILE_REGULAR, parsed.attachments.get(0).fileAttr, "fileAttr");
    }

    private static void testBuildGetFileDataRequest() {
        String additional = FileTransferCodec.buildGetFileDataAdditional(12345L, "0", 0L);
        assertEquals("3039:0:0", additional, "get file data additional");
    }

    private static void testParseReleaseFilesAdditional() {
        FileTransferCodec.ReleaseFilesRequest purePacket = FileTransferCodec.parseReleaseFilesAdditional("12345");
        assertEquals(12345L, purePacket.packetNo, "release packet decimal");
        assertEquals("", purePacket.fileId, "release file id empty");

        FileTransferCodec.ReleaseFilesRequest withFileId = FileTransferCodec.parseReleaseFilesAdditional("3039:0");
        assertEquals(12345L, withFileId.packetNo, "release packet hex");
        assertEquals("0", withFileId.fileId, "release file id");
    }

    private static void assertEquals(Object expected, Object actual, String label) {
        if ((expected == null && actual != null) || (expected != null && !expected.equals(actual))) {
            throw new AssertionError(label + " expected <" + expected + "> but got <" + actual + ">");
        }
    }
}
