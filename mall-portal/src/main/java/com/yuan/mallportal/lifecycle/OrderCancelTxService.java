package com.yuan.mallportal.lifecycle;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.service.MemberAccountService;
import com.yuan.mallportal.member.exception.OrderPlacementConflictException;
import java.time.*;
import java.util.UUID;
import org.springframework.transaction.annotation.*;
public class OrderCancelTxService {
 private final OrderLifecycleMapper mapper; private final OrderResourcesService resources; private final MemberAccountService accounts; private final Clock clock;
 public OrderCancelTxService(OrderLifecycleMapper m,OrderResourcesService r,MemberAccountService a,Clock c){mapper=m;resources=r;accounts=a;clock=c;}
 @Transactional(isolation=Isolation.READ_COMMITTED,rollbackFor=Exception.class)
 public LifecycleResult cancel(MemberIdentity identity,long id){
  if(id<=0)throw new IllegalArgumentException("订单ID无效");
  accounts.requireActiveAccount(identity);
  if(mapper.lockMember(identity.id())==null)throw new OrderNotFoundException();
  accounts.requireActiveAccount(identity);
  var order=mapper.lockOrder(id);
  if(order==null||order.memberId()!=identity.id())throw new OrderNotFoundException();
  return transition(order,false);
 }
 @Transactional(isolation=Isolation.READ_COMMITTED,rollbackFor=Exception.class)
 public LifecycleResult cancelExpired(long id){
  var seed=mapper.findById(id);if(seed==null)throw new OrderNotFoundException();
  if(mapper.lockMember(seed.memberId())==null)throw new IllegalStateException("订单会员丢失");
  var order=mapper.lockOrder(id);if(order==null||order.memberId()!=seed.memberId())throw new OrderNotFoundException();
  return transition(order,true);
 }
 private LifecycleResult transition(OrderState order,boolean expiredOnly){
  if(order.status()==4)return new LifecycleResult(order.id(),4,"ALREADY_CANCELLED");
  if(order.status()!=0){if(expiredOnly)return new LifecycleResult(order.id(),order.status(),"SKIPPED");throw new OrderPlacementConflictException();}
  var now=LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
  if(expiredOnly&&now.isBefore(order.expireAt()))return new LifecycleResult(order.id(),0,"NOT_DUE");
  OrderResourcesService.one(mapper.markCancelled(order.id(),now));
  resources.settle(order,false);
  OrderResourcesService.one(mapper.appendEvent(order.id(),UUID.randomUUID().toString(),"ORDER_CANCELLED",now));
  return new LifecycleResult(order.id(),4,"CANCELLED");
 }
}
