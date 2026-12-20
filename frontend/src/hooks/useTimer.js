import { useState, useEffect, useCallback, useRef } from "react";
export const LOW_TIME_THRESHOLD = 10; // seconds

export function useTimer(onExpire) {
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [isRunning, setIsRunning] = useState(false);

  const onExpireRef = useRef(onExpire);

  useEffect(() => {
    onExpireRef.current = onExpire;
  }, [onExpire]);

  useEffect(() => {
    if (!isRunning) return;

    if (secondsLeft <= 0) {
      setIsRunning(false);
      onExpireRef.current?.();
      return;
    }

    const timeoutId = setTimeout(() => {
      setSecondsLeft((s) => s - 1);
    }, 1000);

    return () => clearTimeout(timeoutId);
  }, [isRunning, secondsLeft]);

  const start = useCallback((seconds) => {
    setSecondsLeft(seconds);
    setIsRunning(true);
  }, []);

  const stop = useCallback(() => {
    setIsRunning(false);
  }, []);

  return { secondsLeft, isRunning, start, stop };
}
