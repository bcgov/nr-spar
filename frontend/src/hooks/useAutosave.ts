import {
  useContext, useEffect, useRef, useState
} from 'react';
import AuthContext from '../contexts/AuthContext';

const DEFAULT_DELAY = 800;
const DEFAULT_MAX_WAIT = 3000;

export type UseAutosaveOptions<T, R = unknown> = {
  data: T;
  onSave: (data: T, previous: T | undefined) => R | Promise<R>;
  /**
   * Called after a successful save with the response and the value that was sent. Returns
   * what the server now holds (typically `sent` with the new `updateTimestamp`), which the
   * hook records as saved; the caller writes the same change into its own state.
   */
  onSaved?: (result: R, sent: T) => T;
  /**
   * Called when a save fails, with the value that was sent and the saved snapshot it was
   * diffed against. For a save made of several requests that failed part way, return what
   * the server now holds (the snapshot with the parts that did save), and the hook records
   * it as saved; return undefined to keep the snapshot. Unlike `markSaved`, this keeps any
   * save scheduled by an edit made while the failed one was in flight.
   */
  onSaveFailed?: (sent: T, previous: T) => T | undefined;
  /**
   * Caller-side gate: `hydrated && editable && valid`. Saves are serialized by the hook,
   * so there is no need to add the caller's pending flag. The hook adds
   * `!conflict` (below) and "still signed in" (AuthContext) itself. All of them block
   * both scheduling and the pagehide/unmount flush.
   */
  enabled?: boolean;
  /** True while the page shows a 409 conflict; nothing is saved until it is cleared. */
  conflict?: boolean;
  /**
   * A data-dependent gate checked when a save actually runs, not only at the last render.
   * Use it for a condition that can change without a render, e.g. one that reads a ref a
   * save in flight updates: a save queued behind it, or flushed on unmount, sees the new
   * value (#2841).
   */
  isSavable?: (data: T) => boolean;
  delay?: number;
  maxWait?: number;
  isEqual?: (a: T, b: T) => boolean;
};

/** What SaveStatus shows. `savedAt` is the last successful save, kept through failures. */
export type AutosaveStatus = {
  state: 'idle' | 'saving' | 'saved' | 'failed' | 'conflict';
  savedAt?: Date;
};

export type UseAutosaveResult<T> = {
  status: AutosaveStatus;
  /** Saves now; resolves true once the latest data is saved (see `save`). */
  flush: () => Promise<boolean>;
  /**
   * Drains pending saves and runs an operation in the same queue, preventing a
   * scheduled save from racing the operation or using its pre-operation version.
   */
  flushAndRunExclusive: <R>(
    operation: () => Promise<R>
  ) => Promise<{ saved: true; result: R } | { saved: false }>;
  cancel: () => void;
  markSaved: (value: T) => void;
  /** Applies a persisted child mutation to live and saved snapshots without marking other edits saved. */
  reconcileSaved: (update: (value: T) => T) => T;
};

const defaultIsEqual = <T>(a: T, b: T): boolean => JSON.stringify(a) === JSON.stringify(b);

function useAutosave<T, R = unknown>({
  data,
  onSave,
  onSaved,
  onSaveFailed,
  enabled = true,
  conflict = false,
  isSavable,
  delay = DEFAULT_DELAY,
  maxWait = DEFAULT_MAX_WAIT,
  isEqual = defaultIsEqual
}: UseAutosaveOptions<T, R>): UseAutosaveResult<T> {
  // After sign-out the token is gone: a pagehide/unmount flush would 401. Sign-out can
  // unmount the page in the same render, so ask the provider live at save time.
  // Outside an AuthProvider (unit tests) there is no isSignedIn: counts as signed in.
  const { isSignedIn } = useContext(AuthContext);
  const isSignedInRef = useRef(isSignedIn);
  isSignedInRef.current = isSignedIn;
  const canSave = enabled && !conflict;
  const isSavableRef = useRef(isSavable);
  isSavableRef.current = isSavable;
  const isSavableNow = (value: T) => !isSavableRef.current || isSavableRef.current(value);
  // Also evaluated per render, so a change in it (re)schedules a save.
  // eslint-disable-next-line react-hooks/refs
  const savable = isSavableNow(data);

  // Latest values held in refs so timer callbacks and event listeners always
  // read current values without needing to re-subscribe.
  const dataRef = useRef(data);
  dataRef.current = data;
  const onSaveRef = useRef(onSave);
  onSaveRef.current = onSave;
  const isEqualRef = useRef(isEqual);
  isEqualRef.current = isEqual;
  const onSavedRef = useRef(onSaved);
  onSavedRef.current = onSaved;
  const onSaveFailedRef = useRef(onSaveFailed);
  onSaveFailedRef.current = onSaveFailed;
  const enabledRef = useRef(canSave);
  enabledRef.current = canSave;

  // Snapshot of the last value we have saved (initialised to the first value).
  const savedRef = useRef<T>(data);
  // Snapshot of the last value a save failed on. Only automatic scheduling
  // honours it, so one failure cannot become a retry loop — the scheduling
  // effect re-runs whenever `enabled` toggles, which a caller gating on its
  // mutation's pending flag does on every attempt. An explicit flush, or
  // leaving the page, still retries.
  const failedRef = useRef<T | null>(null);
  const debounceTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const maxWaitTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const queueRef = useRef<Promise<void>>(Promise.resolve());
  const pendingQueueCountRef = useRef(0);

  const hasFailedOn = (value: T) => (
    failedRef.current !== null && isEqualRef.current(value, failedRef.current)
  );

  const clearTimers = () => {
    if (debounceTimer.current) {
      clearTimeout(debounceTimer.current);
      debounceTimer.current = null;
    }
    if (maxWaitTimer.current) {
      clearTimeout(maxWaitTimer.current);
      maxWaitTimer.current = null;
    }
  };

  const [status, setStatus] = useState<AutosaveStatus>({ state: 'idle' });

  const enqueue = <U>(operation: () => Promise<U>): Promise<U> => {
    const run = () => {
      try {
        return Promise.resolve(operation());
      } catch (error) {
        return Promise.reject(error);
      }
    };
    const runImmediately = pendingQueueCountRef.current === 0;
    pendingQueueCountRef.current += 1;
    const queued = runImmediately ? run() : queueRef.current.then(run, run);
    queueRef.current = queued.then(
      () => { pendingQueueCountRef.current -= 1; },
      () => { pendingQueueCountRef.current -= 1; }
    );
    return queued;
  };

  const saveOnce = async (): Promise<{ saved: true; snapshot: T } | { saved: false }> => {
    clearTimers();
    const { current } = dataRef;
    const previous = savedRef.current;
    if (isEqualRef.current(current, previous)) {
      return { saved: true, snapshot: current };
    }
    if (!enabledRef.current || !isSavableNow(current) || isSignedInRef.current?.() === false) {
      return { saved: false };
    }
    setStatus((prev) => ({ ...prev, state: 'saving' }));
    try {
      const result = await onSaveRef.current(current, previous);
      savedRef.current = onSavedRef.current ? onSavedRef.current(result, current) : current;
      failedRef.current = null;
      setStatus({ state: 'saved', savedAt: new Date() });
      return { saved: true, snapshot: current };
    } catch {
      // Keep the previous saved snapshot (or what the caller says did save) so the
      // next edit still carries this data, but remember the failure so it is not
      // retried unchanged.
      const partlySaved = onSaveFailedRef.current?.(current, previous);
      if (partlySaved !== undefined) {
        savedRef.current = partlySaved;
      }
      failedRef.current = current;
      setStatus((prev) => ({ ...prev, state: 'failed' }));
      return { saved: false };
    }
  };

  // Resolves true once every edit made before or during this drain is saved.
  const drainSaves = async (): Promise<boolean> => {
    clearTimers();
    while (true) {
      // eslint-disable-next-line no-await-in-loop
      const attempt = await saveOnce();
      if (!attempt.saved) {
        return false;
      }
      if (isEqualRef.current(dataRef.current, attempt.snapshot)) {
        return true;
      }
    }
  };

  // All autosave triggers share one queue with exclusive caller operations. A caller can
  // drain edits and run its mutation without a timer starting another save in between.
  const save = (): Promise<boolean> => enqueue(async () => (await saveOnce()).saved);
  const flushAndRunExclusive = <U>(
    operation: () => Promise<U>
  ): Promise<{ saved: true; result: U } | { saved: false }> => enqueue(async () => {
    clearTimers();
    if (!await drainSaves()) {
      return { saved: false };
    }
    return { saved: true, result: await operation() };
  });

  // Schedule a debounced save whenever data changes and differs from the
  // last-saved snapshot. The maxWait timer caps how long continuous edits
  // can defer a save.
  useEffect(() => {
    if (!canSave || !savable || isEqualRef.current(data, savedRef.current) || hasFailedOn(data)) {
      return;
    }
    if (debounceTimer.current) {
      clearTimeout(debounceTimer.current);
    }
    debounceTimer.current = setTimeout(save, delay);
    if (!maxWaitTimer.current) {
      maxWaitTimer.current = setTimeout(save, maxWait);
    }
  }, [data, canSave, savable, delay, maxWait]);

  // Flush pending changes on page hide and on unmount.
  useEffect(() => {
    const handleVisibility = () => {
      if (document.visibilityState === 'hidden') {
        save();
      }
    };
    const handlePageHide = () => { save(); };
    document.addEventListener('visibilitychange', handleVisibility);
    window.addEventListener('pagehide', handlePageHide);
    return () => {
      document.removeEventListener('visibilitychange', handleVisibility);
      window.removeEventListener('pagehide', handlePageHide);
      save();
    };
  }, []);

  const markSaved = (value: T) => {
    clearTimers();
    savedRef.current = value;
    failedRef.current = null;
  };

  const reconcileSaved = (update: (value: T) => T): T => {
    dataRef.current = update(dataRef.current);
    savedRef.current = update(savedRef.current);
    return dataRef.current;
  };

  // A failure stops mattering once the data is back to what is saved: the edit was
  // reverted, or Reload replaced it (markSaved). Derived, so there is nothing to reset.
  // eslint-disable-next-line react-hooks/refs
  const recovered = status.state === 'failed' && isEqual(data, savedRef.current);
  let shownStatus = status;
  if (conflict) {
    // A conflict outranks whatever the last attempt did: nothing saves until Reload.
    shownStatus = { ...status, state: 'conflict' };
  } else if (recovered) {
    shownStatus = { ...status, state: status.savedAt ? 'saved' : 'idle' };
  }

  return {
    status: shownStatus,
    flush: save,
    flushAndRunExclusive,
    cancel: clearTimers,
    markSaved,
    reconcileSaved
  };
}

export default useAutosave;
