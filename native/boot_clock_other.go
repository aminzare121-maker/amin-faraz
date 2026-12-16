//go:build !linux && !android

package main

import "errors"

// No unsupported platform can start a production tunnel with an unverified clock.
func bootNanos()(int64,error){return 0,errors.New("suspend-aware clock unavailable")}
