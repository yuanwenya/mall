package com.yuan.mallportal.member;
import com.yuan.mallmaintenance.OrderRecoveryApplication;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class R15RecoveryArgumentsTest {
 @Test void noReplayWithoutExplicitConfirmation(){
  assertThrows(IllegalArgumentException.class,()->OrderRecoveryApplication.main(new String[]{"--outbox.id=1"}));
 }
 @Test void invalidIdsAreRejectedBeforeSpringOrDatabaseStarts(){
  for(String value:new String[]{"-1","0","1;drop","999999999999999999999999"})
   assertThrows(IllegalArgumentException.class,()->OrderRecoveryApplication.main(new String[]{"--outbox.id="+value,"--broker-loss-confirmed=true"}));
 }
}
