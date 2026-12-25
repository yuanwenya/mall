package com.yuan.mallportal.lifecycle;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.service.MemberAccountService;
public class OrderReadService {
 private final OrderLifecycleMapper mapper;private final MemberAccountService accounts;
 public OrderReadService(OrderLifecycleMapper m,MemberAccountService a){mapper=m;accounts=a;}
 public OrderState owned(MemberIdentity identity,long id){
  accounts.requireActiveAccount(identity);var row=mapper.findById(id);
  if(row==null||row.memberId()!=identity.id())throw new OrderNotFoundException();return row;
 }
 public OrderState ownedBySn(MemberIdentity identity,String sn){
  accounts.requireActiveAccount(identity);var row=mapper.findBySn(sn);
  if(row==null||row.memberId()!=identity.id())throw new OrderNotFoundException();return row;
 }
}
