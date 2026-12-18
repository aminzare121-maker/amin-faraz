package com.amin.v15.tunnelreview;

import java.util.concurrent.atomic.AtomicBoolean;

/** Shared, irreversible cancellation for a preflight run and its parallel workers. */
final class PreflightRunGate {
 private final AtomicBoolean cancelled=new AtomicBoolean();
 boolean active(){return !cancelled.get();}
 void cancel(){cancelled.set(true);}
}
