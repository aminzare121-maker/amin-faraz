package com.amin.v15.tunnelreview;

import java.util.function.BooleanSupplier;

/** Iterate revisions without a fixed count or growing call stack. A null result
 * denotes a terminal state or a recorded blocker, never proof of success. */
final class GoalRevisionLoop {
 interface Step<T>{T run(T current,boolean tryInitialAlternatives)throws Exception;}
 static <T> void run(T initial,BooleanSupplier permit,Step<T> step)throws Exception{
  T current=initial;
  boolean first=true;
  while(current!=null&&permit.getAsBoolean()){
   current=step.run(current,first);
   first=false;
  }
 }
}
