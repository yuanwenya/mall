package com.yuan.mallsearch;
public class SearchFailure extends RuntimeException {
 public SearchFailure(String message){super(message);}
 public SearchFailure(String message,Throwable cause){super(message,cause);}
}

