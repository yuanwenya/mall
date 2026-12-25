package com.yuan.mallportal.lifecycle;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
public class PaymentNotifyVerifier {
 private final byte[] secret;private final String merchant;
 public PaymentNotifyVerifier(String secret,String merchant){
  if(secret==null||secret.length()<32||secret.length()>256||merchant==null||!merchant.matches("[A-Za-z0-9_-]{1,64}"))throw new IllegalStateException("本地沙箱支付必须配置32至256字符密钥和商户号");
  this.secret=secret.getBytes(StandardCharsets.UTF_8);this.merchant=merchant;
 }
 public PaymentFact verify(PaymentFact fact,String signature){
  if(fact==null||signature==null||!signature.matches("[0-9a-fA-F]{64}")||!merchant.equals(fact.merchant())||!"CNY".equals(fact.currency()))throw new SecurityException("支付来源校验失败");
  try{
   var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret,"HmacSHA256"));
   if(!MessageDigest.isEqual(mac.doFinal(fact.canonical().getBytes(StandardCharsets.UTF_8)),HexFormat.of().parseHex(signature)))throw new SecurityException("支付签名无效");
   return fact;
  }catch(GeneralSecurityException e){throw new IllegalStateException("支付验签不可用",e);}
 }
}
