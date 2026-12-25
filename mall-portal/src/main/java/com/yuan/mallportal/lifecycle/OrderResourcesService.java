package com.yuan.mallportal.lifecycle;
import java.util.*;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
public class OrderResourcesService {
 private final OrderLifecycleMapper mapper;
 public OrderResourcesService(OrderLifecycleMapper mapper){this.mapper=mapper;}
 @Transactional(propagation=Propagation.MANDATORY,rollbackFor=Exception.class)
 public void settle(OrderState order,boolean paid){
  if(!TransactionSynchronizationManager.isActualTransactionActive()||TransactionSynchronizationManager.isCurrentTransactionReadOnly())throw new IllegalStateException("资源处理需要可写事务");
  var rows=mapper.items(order.id());if(rows==null||rows.isEmpty()||rows.size()>100)throw new IllegalStateException("订单项异常");
  var seen=new HashSet<Long>();
  if(rows.stream().anyMatch(Objects::isNull))throw new IllegalStateException("订单项异常");
  for(var line:rows.stream().sorted(Comparator.comparingLong(StockLine::skuId)).toList()){
   if(line==null||line.skuId()<=0||line.quantity()<1||line.quantity()>999||!seen.add(line.skuId()))throw new IllegalStateException("订单项异常");
   one(paid?mapper.consumeStock(line.skuId(),line.quantity()):mapper.releaseStock(line.skuId(),line.quantity()));
  }
  if(order.memberCouponId()!=null)one(paid?mapper.useCoupon(order.id(),order.memberId(),order.memberCouponId()):mapper.releaseCoupon(order.id(),order.memberId(),order.memberCouponId()));
  if(order.usedPoints()<0)throw new IllegalStateException("订单积分异常");
  if(order.usedPoints()>0){
   one(mapper.settlePoints(order.id(),order.memberId(),order.usedPoints(),paid?"USED":"RELEASED"));
   one(paid?mapper.deductPoints(order.memberId(),order.usedPoints()):mapper.unfreezePoints(order.memberId(),order.usedPoints()));
  }
 }
 static void one(int count){if(count!=1)throw new IllegalStateException("订单资源处理行数异常");}
}
