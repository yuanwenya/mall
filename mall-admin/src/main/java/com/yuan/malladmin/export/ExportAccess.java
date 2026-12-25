package com.yuan.malladmin.export;
public interface ExportAccess {
    long currentOwner();
    boolean mayRun(long ownerId);
}
