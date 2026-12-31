import { useCallback, useEffect, useState } from 'react';

const SHORT_COOLDOWN_LIMIT_SEC = 120;

/**
 * Manages a temporary client-side countdown after receiving HTTP 429 or 503 with {@code Retry-After}.
 * By default only locks submit buttons when {@code retryAfterSeconds < 120}.
 */
export function useRetryCooldown(maxLockSeconds = SHORT_COOLDOWN_LIMIT_SEC) {
  const [untilMs, setUntilMs] = useState<number | null>(null);
  const [remainingSeconds, setRemainingSeconds] = useState(0);

  useEffect(() => {
    if (!untilMs) {
      setRemainingSeconds(0);
      return;
    }

    const tick = () => {
      const left = Math.max(0, Math.ceil((untilMs - Date.now()) / 1000));
      setRemainingSeconds(left);
      if (left <= 0) {
        setUntilMs(null);
      }
    };

    tick();
    const timer = window.setInterval(tick, 1000);
    return () => window.clearInterval(timer);
  }, [untilMs]);

  const startCooldown = useCallback(
    (retryAfterSeconds?: number) => {
      if (
        typeof retryAfterSeconds === 'number' &&
        Number.isFinite(retryAfterSeconds) &&
        retryAfterSeconds > 0 &&
        retryAfterSeconds < maxLockSeconds
      ) {
        const rounded = Math.ceil(retryAfterSeconds);
        setUntilMs(Date.now() + rounded * 1000);
        setRemainingSeconds(rounded);
      }
    },
    [maxLockSeconds],
  );

  const clearCooldown = useCallback(() => {
    setUntilMs(null);
    setRemainingSeconds(0);
  }, []);

  return {
    remainingSeconds,
    isCoolingDown: remainingSeconds > 0,
    startCooldown,
    clearCooldown,
  };
}
