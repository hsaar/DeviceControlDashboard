// Spring Boot 백엔드(/api/pcs) 호출

// UNKNOWN: 확인 안 됨, OFFLINE: ESP32 보드 연결 끊김
export type PcStatus = 'ON' | 'OFF' | 'UNKNOWN' | 'OFFLINE';
export type PcCommand = 'ON' | 'OFF' | 'FORCE_OFF';

export interface Pc {
  id: number;
  groupNo: number;
  pcNo: number;
  name: string;
  status: PcStatus;
  /** 이름을 정하지 않은 채널이면 "채널 1" 같은 기본 이름 */
  channelName: string;
  /** false: 설정에서 숨긴 PC */
  enabled: boolean;
  /** true: 여러 대를 한 번에 끄는 명령에서 제외 */
  protectedPc: boolean;
  /** true: 자동 예약에 따라 켜고 끔 */
  autoMode: boolean;
  /** true: 전체 켜기의 순서를 기다리는 중 */
  queued: boolean;
}

const TIMEOUT_MS = 5000;

/** 로그인이 풀렸을 때 App에 알리는 이벤트 */
export const LOGGED_OUT = 'logged-out';

const csrfCookie = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1];

/** 다른 사이트가 몰래 명령을 보내지 못하게, 서버가 준 토큰을 함께 보내야 한다. */
async function csrfToken(): Promise<string> {
  if (!csrfCookie()) await fetch('/api/me', { signal: AbortSignal.timeout(TIMEOUT_MS) });
  return decodeURIComponent(csrfCookie() ?? '');
}

interface RequestOptions {
  method?: 'POST' | 'PATCH' | 'PUT' | 'DELETE';
  /** 객체는 JSON으로, URLSearchParams는 폼으로 보낸다. */
  body?: object;
  timeout?: number;
}

/** 실패하면 서버의 안내 문장을, 없으면 `${what} 실패 (코드)`를 담은 Error를 던진다. */
async function request(what: string, url: string, { method, body, timeout = TIMEOUT_MS }: RequestOptions = {}) {
  const headers: Record<string, string> = {};
  if (method) headers['X-XSRF-TOKEN'] = await csrfToken();
  const isForm = body instanceof URLSearchParams;
  if (body && !isForm) headers['Content-Type'] = 'application/json';
  const res = await fetch(url, {
    method,
    headers,
    body: isForm ? body : body && JSON.stringify(body),
    signal: AbortSignal.timeout(timeout),
  });
  if (res.ok) return res;
  if (res.status === 401 && url !== '/api/login') window.dispatchEvent(new Event(LOGGED_OUT));
  const isText = res.headers.get('Content-Type')?.startsWith('text/plain');
  throw new Error((isText && (await res.text())) || `${what} 실패 (${res.status})`);
}

/** ADMIN: 제어와 설정, VIEWER: 조회만 */
export type Role = 'ADMIN' | 'VIEWER';

/** username이 null이면 로그인하지 않은 상태 */
export interface Me {
  username: string | null;
  role: Role | null;
  setupRequired: boolean;
  setupAllowed: boolean;
}

export interface Account {
  id: number;
  username: string;
  role: Role;
}

export const fetchMe = async (): Promise<Me> => (await request('로그인 확인', '/api/me')).json();

export async function login(username: string, password: string): Promise<void> {
  await request('로그인', '/api/login', { method: 'POST', body: new URLSearchParams({ username, password }) });
}

export async function logout(): Promise<void> {
  await request('로그아웃', '/api/logout', { method: 'POST' });
}

export async function setup(username: string, password: string): Promise<void> {
  await request('계정 만들기', '/api/setup', { method: 'POST', body: { username, password } });
}

export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  await request('비밀번호 변경', '/api/me/password', { method: 'POST', body: { currentPassword, newPassword } });
}

export const fetchUsers = async (): Promise<Account[]> => (await request('계정 조회', '/api/users')).json();

export async function createUser(username: string, password: string, role: Role): Promise<void> {
  await request('계정 추가', '/api/users', { method: 'POST', body: { username, password, role } });
}

export async function resetPassword(id: number, password: string): Promise<void> {
  await request('비밀번호 변경', `/api/users/${id}/password`, { method: 'PUT', body: { password } });
}

export async function changeRole(id: number, role: Role): Promise<void> {
  await request('권한 변경', `/api/users/${id}/role`, { method: 'PUT', body: { role } });
}

/** 계정 변경 기록 한 줄. role은 추가하거나 권한을 바꿨을 때의 새 권한 */
export interface AccountLog {
  id: number;
  actor: string;
  target: string;
  action: 'CREATE' | 'DELETE' | 'ROLE' | 'PASSWORD';
  role: Role | null;
  createdAt: string;
}

export const ACCOUNT_LOG_PAGE = 20;

/** 최신 기록부터 20개. beforeId를 주면 그보다 이전 기록 */
export const fetchAccountLogs = async (beforeId?: number): Promise<AccountLog[]> =>
  (await request('계정 기록 조회', `/api/users/logs${beforeId ? `?beforeId=${beforeId}` : ''}`)).json();

export async function deleteUser(id: number): Promise<void> {
  await request('계정 삭제', `/api/users/${id}`, { method: 'DELETE' });
}

export const fetchPcs = async (): Promise<Pc[]> => (await request('상태 조회', '/api/pcs')).json();

export type BoardState = 'ONLINE' | 'OFFLINE' | 'UNKNOWN';

/** 서버가 알려 주는 MySQL, MQTT 브로커, 보드(group_no)의 연결 상태 */
export interface Health {
  dbConnected: boolean;
  mqttConnected: boolean;
  backupFailed: boolean;
  boards: Record<number, BoardState>;
}

export const fetchHealth = async (): Promise<Health> => (await request('서버 상태 조회', '/api/health')).json();

export async function sendCommand(pc: Pc, cmd: PcCommand): Promise<void> {
  await request('명령 전송', `/api/pcs/${pc.groupNo}/${pc.pcNo}/cmd`, { method: 'POST', body: { cmd } });
}

export interface BulkResult {
  sent: number[];
  skipped: { id: number; name: string; reason: string }[];
}

/** ON은 서버가 한 대씩 차례로 보낸다. */
export async function sendBulkCommand(ids: number[], cmd: PcCommand): Promise<BulkResult> {
  const res = await request('명령 전송', '/api/pcs/cmd', { method: 'POST', body: { ids, cmd }, timeout: TIMEOUT_MS * 2 });
  return res.json();
}

/** 순서를 기다리는 켜기를 취소하고, 취소된 PC의 id를 받는다. */
export async function cancelPowerOn(): Promise<number[]> {
  return (await request('순차 부팅 취소', '/api/pcs/power-on-queue', { method: 'DELETE' })).json();
}

export async function updatePc(
  id: number,
  changes: { name?: string; enabled?: boolean; protectedPc?: boolean; autoMode?: boolean },
): Promise<void> {
  await request('저장', `/api/pcs/${id}`, { method: 'PATCH', body: changes });
}

/** 빈 이름을 보내면 기본 이름으로 돌아간다. enabled는 채널의 모든 PC에 적용된다. */
export async function updateChannel(groupNo: number, changes: { name?: string; enabled?: boolean }): Promise<void> {
  await request('저장', `/api/channels/${groupNo}`, { method: 'PATCH', body: changes });
}

/** 자동 예약. groupNo가 null이면 모든 채널, days는 1(월)~7(일)을 이어 쓴 값("12345"은 평일) */
export interface ScheduleInput {
  groupNo: number | null;
  days: string;
  time: string;
  cmd: 'ON' | 'OFF';
  enabled: boolean;
}

export interface Schedule extends ScheduleInput {
  id: number;
  lastRunAt: string | null;
  lastResult: string | null;
}

export const fetchSchedules = async (): Promise<Schedule[]> => (await request('예약 조회', '/api/schedules')).json();

export async function createSchedule(schedule: ScheduleInput): Promise<void> {
  await request('예약 추가', '/api/schedules', { method: 'POST', body: schedule });
}

export async function updateSchedule(id: number, schedule: ScheduleInput): Promise<void> {
  await request('예약 저장', `/api/schedules/${id}`, { method: 'PUT', body: schedule });
}

export async function deleteSchedule(id: number): Promise<void> {
  await request('예약 삭제', `/api/schedules/${id}`, { method: 'DELETE' });
}

export type LogType = 'STATUS' | 'CMD';

/** 기록 한 줄. 삭제된 PC의 기록이면 groupNo, pcNo, name이 null이다. */
export interface PcLog {
  id: number;
  groupNo: number | null;
  pcNo: number | null;
  name: string | null;
  eventType: LogType;
  value: string;
  createdAt: string | null;
  /** 명령한 사람. 상태 기록이면 null */
  username: string | null;
}

export interface PcLogPage {
  items: PcLog[];
  page: number;
  totalPages: number;
  totalCount: number;
}

export const fetchLogs = async (query: string): Promise<PcLogPage> =>
  (await request('기록 조회', `/api/logs?${query}`)).json();

/** 연결 대상. groupNo는 보드 번호이고 0이면 Mosquitto */
export interface StatusTarget {
  groupNo: number;
  state: BoardState;
  /** 지금 상태가 시작된 시각. 알 수 없으면 null */
  since: string | null;
  /** true: since는 서버가 나중에 확인한 시각이라, 실제로는 그 전부터일 수 있음 */
  checkedLater: boolean;
  /** 서버를 켠 뒤 보드에서 마지막으로 메시지를 받은 시각 */
  lastMessageAt: string | null;
  /** Wi-Fi 신호 세기(dBm). 모르면 null */
  rssi: number | null;
  /** 최근 7일 동안 끊긴 횟수 */
  recentDrops: number;
}

export interface SystemStatus {
  now: string;
  startedAt: string;
  lastBackupAt: string | null;
  targets: StatusTarget[];
}

export interface ConnectionLog {
  id: number;
  groupNo: number;
  online: boolean;
  checkedLater: boolean;
  createdAt: string;
}

export const CONNECTION_LOG_COUNT = 30; // 서버의 StatusController와 같아야 한다.

export const fetchStatus = async (): Promise<SystemStatus> => (await request('상태 조회', '/api/status')).json();

/** 최신순. before를 주면 그 id보다 오래된 이력 */
export async function fetchConnectionLogs(groupNo: string, before?: number): Promise<ConnectionLog[]> {
  const params = new URLSearchParams();
  if (groupNo) params.set('groupNo', groupNo);
  if (before) params.set('before', String(before));
  return (await request('이력 조회', `/api/connection-logs?${params}`)).json();
}
