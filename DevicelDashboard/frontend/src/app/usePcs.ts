import { useCallback, useEffect, useRef, useState } from 'react';
import { cancelPowerOn, fetchHealth, fetchPcs, sendBulkCommand, sendCommand, Health, Pc, PcCommand, PcStatus } from './api';

const POLL_MS = 2000;

// 명령을 보낸 뒤 실제 상태가 바뀌기를 기다리는 최대 시간
const WAIT_MS: Record<PcCommand, number> = {
  ON: 20_000,
  OFF: 90_000, // 윈도우 정상 종료는 오래 걸릴 수 있음
  FORCE_OFF: 15_000,
};

type Pending = Record<number, { cmd: PcCommand; until: number }>;

function messageOf(e: unknown): string {
  return e instanceof Error && e.name === 'Error' ? e.message : '서버로 명령을 보내지 못했습니다.';
}

/** PC 상태를 주기적으로 조회하고, 명령 전송 후 실제 상태가 바뀔 때까지 추적한다. */
export function usePcs() {
  const [pcs, setPcs] = useState<Pc[] | null>(null);
  // undefined: 아직 확인 전, null: 서버에 연결할 수 없음
  const [health, setHealth] = useState<Health | null | undefined>(undefined);
  const [notice, setNotice] = useState<string | null>(null);
  const [pending, setPendingState] = useState<Pending>({});
  const pendingRef = useRef<Pending>({});
  // 명령에 응답하지 않은 PC와 그때의 상태. 상태가 바뀌거나 명령을 다시 보내면 지운다.
  const [failed, setFailed] = useState<Record<number, PcStatus>>({});

  const setPending = useCallback((next: Pending) => {
    pendingRef.current = next;
    setPendingState(next);
  }, []);

  useEffect(() => {
    let stopped = false;
    let timer: number | undefined;

    const poll = async () => {
      try {
        const nextHealth = await fetchHealth().catch(() => null);
        if (stopped) return;
        setHealth(nextHealth);
        if (!nextHealth?.dbConnected) throw new Error('PC 목록을 조회할 수 없음');

        const list = await fetchPcs();
        if (stopped) return;
        setPcs(list);

        const next: Pending = {};
        const timedOut: Pc[] = [];
        for (const pc of list) {
          const p = pendingRef.current[pc.id];
          if (!p || pc.status === (p.cmd === 'ON' ? 'ON' : 'OFF')) continue;
          // 순서를 기다리는 동안에는 시간을 재지 않는다.
          if (pc.queued) next[pc.id] = { ...p, until: Date.now() + WAIT_MS[p.cmd] };
          else if (Date.now() > p.until) timedOut.push(pc);
          else next[pc.id] = p;
        }
        setPending(next);
        setFailed(prev => ({
          ...Object.fromEntries(list.filter(pc => prev[pc.id] === pc.status).map(pc => [pc.id, pc.status])),
          ...Object.fromEntries(timedOut.map(pc => [pc.id, pc.status])),
        }));
        if (timedOut.length > 0) {
          setNotice(`${timedOut.map(pc => pc.name).join(', ')}: 명령을 보냈지만 상태가 바뀌지 않았습니다. ESP32와 PC를 확인하세요.`);
        }
      } catch {
        // 끊긴 곳은 health로 표시한다. 목록은 마지막으로 받은 값을 유지한다.
      }
      if (!stopped) timer = window.setTimeout(poll, POLL_MS);
    };

    poll();
    return () => {
      stopped = true;
      window.clearTimeout(timer);
    };
  }, [setPending]);

  const addPending = useCallback(
    (targets: Pc[], cmd: PcCommand) => {
      const until = Date.now() + WAIT_MS[cmd];
      setFailed(prev => Object.fromEntries(Object.entries(prev).filter(([id]) => !targets.some(pc => pc.id === Number(id)))));
      setPending({ ...pendingRef.current, ...Object.fromEntries(targets.map(pc => [pc.id, { cmd, until }])) });
    },
    [setPending],
  );

  const removePending = useCallback(
    (ids: number[]) => {
      setPending(
        Object.fromEntries(Object.entries(pendingRef.current).filter(([id]) => !ids.includes(Number(id)))),
      );
    },
    [setPending],
  );

  const send = useCallback(
    async (pc: Pc, cmd: PcCommand) => {
      setNotice(null);
      addPending([pc], cmd);
      try {
        await sendCommand(pc, cmd);
      } catch (e) {
        removePending([pc.id]);
        setNotice(`${pc.name}: ${messageOf(e)}`);
      }
    },
    [addPending, removePending],
  );

  const sendBulk = useCallback(
    async (targets: Pc[], cmd: PcCommand) => {
      setNotice(null);
      addPending(targets, cmd);
      try {
        const { sent, skipped } = await sendBulkCommand(targets.map(pc => pc.id), cmd);
        removePending(targets.map(pc => pc.id).filter(id => !sent.includes(id)));
        if (skipped.length > 0) {
          const reasons = skipped.map(s => `${s.name}(${s.reason.replace(/\.$/, '')})`).join(', ');
          setNotice(`${sent.length}대에 보냈고 ${skipped.length}대는 보내지 않았습니다: ${reasons}`);
        }
      } catch (e) {
        removePending(targets.map(pc => pc.id));
        setNotice(messageOf(e));
      }
    },
    [addPending, removePending],
  );

  /** 설정을 저장한 뒤 목록을 바로 다시 받는다. 실패해도 2초 안에 다시 조회된다. */
  const refresh = useCallback(async () => {
    await fetchPcs().then(setPcs, () => {});
  }, []);

  const cancelQueue = useCallback(async () => {
    setNotice(null);
    try {
      removePending(await cancelPowerOn());
      await refresh();
    } catch (e) {
      setNotice(messageOf(e));
    }
  }, [refresh, removePending]);

  return { pcs, health, notice, clearNotice: () => setNotice(null), pending, failed, send, sendBulk, cancelQueue, refresh };
}
