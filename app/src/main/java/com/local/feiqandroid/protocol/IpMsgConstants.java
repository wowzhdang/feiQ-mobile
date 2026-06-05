package com.local.feiqandroid.protocol;

public final class IpMsgConstants {
    public static final int DEFAULT_PORT = 2425;

    public static final long IPMSG_NOOPERATION = 0x00000000L;
    public static final long IPMSG_BR_ENTRY = 0x00000001L;
    public static final long IPMSG_BR_EXIT = 0x00000002L;
    public static final long IPMSG_ANSENTRY = 0x00000003L;
    public static final long IPMSG_SENDMSG = 0x00000020L;
    public static final long IPMSG_RECVMSG = 0x00000021L;
    public static final long IPMSG_GETFILEDATA = 0x00000060L;
    public static final long IPMSG_RELEASEFILES = 0x00000061L;

    public static final long IPMSG_SENDCHECKOPT = 0x00000100L;
    public static final long IPMSG_FILEATTACHOPT = 0x00200000L;

    public static final long IPMSG_FILE_REGULAR = 0x00000001L;

    public static final char FILELIST_SEPARATOR = '\u0007';

    private IpMsgConstants() {
    }
}
