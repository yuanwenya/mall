package com.yuan.mallsearch;
import jakarta.servlet.*;import jakarta.servlet.http.*;import java.io.IOException;import java.util.UUID;
import org.springframework.stereotype.Component;import org.springframework.web.filter.OncePerRequestFilter;
@Component public class SearchTraceFilter extends OncePerRequestFilter {
 protected void doFilterInternal(HttpServletRequest q,HttpServletResponse r,FilterChain chain)throws ServletException,IOException{
  var h=q.getHeader("X-Trace-Id");String id=h!=null&&h.matches("[0-9a-fA-F]{32}")?h:UUID.randomUUID().toString().replace("-","");
  q.setAttribute("searchTrace",id);r.setHeader("X-Trace-Id",id);
  try(var scope=com.yuan.mallsearch.deployment.TraceScope.open(id)){chain.doFilter(q,r);}
 }
}

