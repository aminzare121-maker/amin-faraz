//go:build linux || android

package main

import (
 "syscall"
 "unsafe"
)

// Linux CLOCK_BOOTTIME includes suspended time, unlike CLOCK_MONOTONIC.
// Production Android builds use ARM64; the isolated emulator uses AMD64.
func bootNanos()(int64,error){
 var ts syscall.Timespec
 _,_,errno:=syscall.Syscall(syscall.SYS_CLOCK_GETTIME,7,uintptr(unsafe.Pointer(&ts)),0)
 if errno!=0{return 0,errno}
 return ts.Nano(),nil
}
