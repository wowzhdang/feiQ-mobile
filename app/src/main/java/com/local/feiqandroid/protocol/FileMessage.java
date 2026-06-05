package com.local.feiqandroid.protocol;

import java.util.Collections;
import java.util.List;

public final class FileMessage {
    public final String message;
    public final List<FileAttachment> attachments;

    public FileMessage(String message, List<FileAttachment> attachments) {
        this.message = message == null ? "" : message;
        this.attachments = Collections.unmodifiableList(attachments);
    }
}

