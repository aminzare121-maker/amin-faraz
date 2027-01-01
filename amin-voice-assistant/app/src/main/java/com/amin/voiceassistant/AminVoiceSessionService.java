package com.amin.voiceassistant.owner;
import android.content.*;
import android.os.Bundle;
import android.service.voice.*;
import android.widget.Toast;

public final class AminVoiceSessionService extends VoiceInteractionSessionService {
 @Override public VoiceInteractionSession onNewSession(Bundle args){return new VoiceInteractionSession(this){
  @Override public void onPrepareShow(Bundle args,int flags){super.onPrepareShow(args,flags);setUiEnabled(false);}
  @Override public void onShow(Bundle args,int flags){super.onShow(args,flags);
   String unlock=args==null?null:args.getString("amin_secure_unlock_token");
   if(unlock!=null){Intent secure=AminVoiceInteraction.secureUnlockIntent(AminVoiceSessionService.this,unlock);if(secure==null){hide();return;}try{startAssistantActivity(secure);}catch(RuntimeException e){hide();}return;}
   Intent i=AminVoiceInteraction.claim(AminVoiceSessionService.this,args==null?null:args.getString("amin_launch_token"));
   if(i==null){hide();return;}
   try{startAssistantActivity(i);Toast.makeText(AminVoiceSessionService.this,"درخواست باز کردن اپ به دستیار رسمی اندروید تحویل شد.",Toast.LENGTH_SHORT).show();}
   catch(RuntimeException e){Toast.makeText(AminVoiceSessionService.this,"اندروید باز کردن اپ با دستیار رسمی را نپذیرفت.",Toast.LENGTH_LONG).show();}
   finally{hide();}
  }
 };}
}
