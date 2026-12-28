import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchPcs, sendCommand, Pc, PcCommand } from './api';

const POLL_MS = 2000;

// 명령을 보낸 뒤 실제 상태가 바뀌기를 기다리는 최대 시간
const WAIT_MS: Record<PcCommand, number> = {
  ON: 20_000,
  OFF: 90_000, // 윈도우 정상 종료는 오래 걸릴 수 있음
  FORCE_OFF: 15_000,
};

type Pending = Record<number, { cmd: PcCommand; until: number }>;

/** PC 상태를 주기적으로 조회하고, 명령 전송 후 실제 상태가 바뀔 때까지 추적한다. */
export function usePcs() {
  const [pcs, setPcs] = useState<Pc[] | null>(null);
  const [offline, setOffline] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [pending, setPendingState] = useState<Pending>({});
  const pendingRef = useRef<Pending>({});

  const setPending = useCallback((next: Pending) => {
    pendingRef.current = next;
    setPendingState(next);
  }, []);

  useEffect(() => {
    let stopped = false;
    let timer: number | undefined;

    const poll = async () => {
      try {
        const list = await fetchPcs();
        if (stopped) return;
        setPcs(list);
        setOffline(false);

        const next: Pending = {};
        const timedOut: string[] = [];
        for (const pc of list) {
          const p = pendingRef.current[pc.id];
          if (!p || pc.status === (p.cmd === 'ON' ? 'ON' : 'OFF')) continue;
          if (Date.now() > p.until) timedOut.push(pc.name);
          else next[pc.id] = p;
        }
        setPending(next);
        if (timedOut.length > 0) {
          setNotice(`${timedOut.join(', ')}: 명령을 보냈지만 상태가 바뀌지 않았습니다. ESP32와 PC를 확인하세요.`);
        }
      } catch {
        if (!stopped) setOffline(true);
      }
      if (!stopped) timer = window.setTimeout(poll, POLL_MS);
    };

    poll();
    return () => {
      stopped = true;
      window.clearTimeout(timer);
    };
  }, [setPending]);

  const send = useCallback(
    async (targets: Pc[], cmd: PcCommand) => {
      setNotice(null);
      const until = Date.now() + WAIT_MS[cmd];
      const added = Object.fromEntries(targets.map(pc => [pc.id, { cmd, until }]));
      setPending({ ...pendingRef.current, ...added });

      await Promise.all(
        targets.map(async pc => {
          try {
            await sendCommand(pc, cmd);
          } catch (e) {
            const { [pc.id]: _, ...rest } = pendingRef.current;
            setPending(rest);
            setNotice(`${pc.name}: ${e instanceof Error ? e.message : '명령 전송 실패'}`);
          }
        }),
      );
    },
    [setPending],
  );

  return { pcs, offline, notice, clearNotice: () => setNotice(null), pending, send };
}
