package com.yuan.mallportal.lifecycle;
public record ExpiryScanSettings(int pageSize, int maxPages, String instanceId) {
 public ExpiryScanSettings {
  if(pageSize<1||pageSize>100||maxPages<1||maxPages>20||instanceId==null||!instanceId.matches("[A-Za-z0-9_.-]{1,64}"))
   throw new IllegalArgumentException("Invalid expiry scan settings");
 }
 public static ExpiryScanSettings defaults(){return new ExpiryScanSettings(20,5,"local");}
}

