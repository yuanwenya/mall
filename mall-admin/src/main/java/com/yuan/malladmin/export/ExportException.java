package com.yuan.malladmin.export;
public class ExportException extends RuntimeException {
    private final int status;
    public ExportException(int status, String message) { super(message); this.status = status; }
    public int status() { return status; }
}
