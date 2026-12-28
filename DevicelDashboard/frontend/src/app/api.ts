// Spring Boot 백엔드(/api/pcs) 호출

export type PcStatus = 'ON' | 'OFF' | 'UNKNOWN';
export type PcCommand = 'ON' | 'OFF' | 'FORCE_OFF';

export interface Pc {
  id: number;
  groupNo: number;
  pcNo: number;
  name: string;
  status: PcStatus;
}

const TIMEOUT_MS = 5000;

export async function fetchPcs(): Promise<Pc[]> {
  const res = await fetch('/api/pcs', { signal: AbortSignal.timeout(TIMEOUT_MS) });
  if (!res.ok) throw new Error(`상태 조회 실패 (${res.status})`);
  return res.json();
}

export async function sendCommand(pc: Pc, cmd: PcCommand): Promise<void> {
  const res = await fetch(`/api/pcs/${pc.groupNo}/${pc.pcNo}/cmd`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ cmd }),
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
  if (res.ok) return;
  const isText = res.headers.get('Content-Type')?.startsWith('text/plain');
  throw new Error(isText ? await res.text() : `명령 전송 실패 (${res.status})`);
}
