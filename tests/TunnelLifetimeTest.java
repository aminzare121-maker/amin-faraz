package com.amin.v15.tunnelreview;
public final class TunnelLifetimeTest {
 public static void main(String[] args){
  if(TunnelLifetime.minutes(33,true)!=1440||TunnelLifetime.minutes(34,true)!=1440||TunnelLifetime.minutes(35,true)!=10||TunnelLifetime.minutes(36,true)!=10||TunnelLifetime.minutes(33,false)!=10||TunnelLifetime.minutes(25,true)!=10||OwnerSession.TTL_MS!=600000L)throw new AssertionError("transport or authorization lifetime");
  if(!TunnelLifetime.keepAfterTaskRemoved(1440)||TunnelLifetime.keepAfterTaskRemoved(10)||TunnelLifetime.keepAfterTaskRemoved(0)||TunnelLifetime.keepAfterTaskRemoved(1441))throw new AssertionError("explicit extended transport only");
  if(!TunnelLifetime.unexpired(100,600099,10)||TunnelLifetime.unexpired(100,600100,10)||TunnelLifetime.unexpired(100,99,10)||TunnelLifetime.unexpired(-1,0,10)||TunnelLifetime.unexpired(100,86400100,1440))throw new AssertionError("elapsed deadline");
  System.out.println("Tunnel lifetime policy PASS");
 }
}
