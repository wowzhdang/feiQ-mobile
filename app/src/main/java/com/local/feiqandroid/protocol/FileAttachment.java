package com.local.feiqandroid.protocol;

public final class FileAttachment {
    public final String fileId;
    public final String fileName;
    public final long size;
    public final long mtime;
    public final long fileAttr;

    public FileAttachment(String fileId, String fileName, long size, long mtime, long fileAttr) {
        this.fileId = fileId == null ? "0" : fileId;
        this.fileName = fileName == null ? "file.bin" : fileName;
        this.size = size;
        this.mtime = mtime;
        this.fileAttr = fileAttr;
    }
}

