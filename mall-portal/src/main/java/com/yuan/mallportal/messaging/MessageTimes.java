package com.yuan.mallportal.messaging;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ThreadLocalRandom;
final class MessageTimes {
 private MessageTimes(){}
 static LocalDateTime now(Clock clock){return LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);}
 static LocalDateTime retry(LocalDateTime now,int attempt){long base=Math.min(300,1L<<Math.min(Math.max(attempt,1),8));return now.plusSeconds(base+ThreadLocalRandom.current().nextLong(base/4+1));}
 static void one(int n){if(n!=1)throw new IllegalStateException("Message row ownership lost");}
}

