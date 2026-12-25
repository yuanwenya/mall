package com.yuan.mallportal.lifecycle;
import java.time.LocalDateTime;
/** Failed outcomes do not prove an uncertain database commit rolled back. */
public record ExpiryScanReport(String runId,String instanceId,LocalDateTime cutoff,long upperId,
 int pages,int examined,int cancelled,int alreadyCancelled,int skipped,int notDue,int missing,int failed,
 boolean more,boolean aborted,boolean overlapping) {}

