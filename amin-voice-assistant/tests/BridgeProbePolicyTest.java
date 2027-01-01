package com.amin.voiceassistant.owner;
public final class BridgeProbePolicyTest{
 public static void main(String[] args){String id="12345678-1234-1234-1234-123456789abc",challenge="87654321-4321-4321-4321-cba987654321";long created=1000000,now=created+3000;int n=0;
 for(int mask=0;mask<64;mask++){String response=(mask&1)!=0?id:"bad",echo=(mask&2)!=0?challenge:"bad",protocol=(mask&4)!=0?BridgeProbePolicy.PROTOCOL:"bad",action=(mask&8)!=0?BridgeProbePolicy.ACTION:"delete_files";long at=(mask&16)!=0?now:created+BridgeProbePolicy.TTL,clock=(mask&32)!=0?now:created+BridgeProbePolicy.TTL+10000;boolean actual=BridgeProbePolicy.reply(id,challenge,created,clock,response,echo,protocol,action,at);if(actual!=(mask==63))throw new AssertionError("mask "+mask);n++;}
 if(BridgeProbePolicy.reply(id,challenge,created,now,id,challenge,BridgeProbePolicy.PROTOCOL,"launch_any_app",now))throw new AssertionError();n++;
 if(BridgeProbePolicy.reply(id,challenge,created,now,id,challenge,BridgeProbePolicy.PROTOCOL,"send_sms",now))throw new AssertionError();n++;
 System.out.println("PASS "+n+" fresh same-request read-only bridge response guards");
 }
}
