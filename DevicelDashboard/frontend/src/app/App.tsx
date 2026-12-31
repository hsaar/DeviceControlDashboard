import { useCallback, useEffect, useState } from 'react';
import { BrowserRouter, Link, Routes, Route, Navigate } from 'react-router';
import Account, { ROLE_NAME } from './components/Account';
import AuthForm from './components/AuthForm';
import { messageOf } from './components/Field';
import Dashboard from './components/Dashboard';
import { useFilter } from './components/DeviceFilter';
import ChannelControl from './components/ChannelControl';
import ChannelMatrix from './components/ChannelMatrix';
import Schedules from './components/Schedules';
import Settings from './components/Settings';
import Logs from './components/Logs';
import ConnectionStatus from './components/ConnectionStatus';
import { fetchMe, logout, LOGGED_OUT, Me, Pc, PcCommand, Role } from './api';
import { usePcs } from './usePcs';

export interface Device extends Pc {
  isOn: boolean;
  /** 보냈지만 아직 상태에 반영되지 않은 명령 */
  pendingCmd?: PcCommand;
  /** 명령을 보냈지만 제시간에 상태가 바뀌지 않음 */
  failed: boolean;
}

/** ESP32 한 대가 담당하는 PC 묶음 (DB의 group_no) */
export interface ChannelData {
  id: number;
  name: string;
  /** 사용 중인 PC */
  devices: Device[];
  /** 숨긴 PC까지 포함한 채널의 모든 자리 */
  slots: Device[];
}

/** 로그인했을 때만 대시보드를 보여 준다. 주소는 그대로여서 로그인하면 보려던 화면이 나온다. */
function App() {
  const [me, setMe] = useState<Me | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadMe = useCallback(async () => {
    try {
      setMe(await fetchMe());
      setError(null);
    } catch (e) {
      setError(messageOf(e));
    }
  }, []);

  useEffect(() => {
    loadMe();
    window.addEventListener(LOGGED_OUT, loadMe);
    return () => window.removeEventListener(LOGGED_OUT, loadMe);
  }, [loadMe]);

  // 서버나 DB가 꺼져 있으면 켜질 때까지 다시 확인한다.
  useEffect(() => {
    if (!error) return;
    const timer = window.setInterval(loadMe, 3000);
    return () => window.clearInterval(timer);
  }, [error, loadMe]);

  if (!me) {
    return (
      <div role="status" className="min-h-screen flex items-center justify-center p-4 text-center text-gray-700">
        {error ? `${error} 연결되면 자동으로 표시됩니다.` : '불러오는 중입니다.'}
      </div>
    );
  }
  if (!me.username) {
    return <AuthForm setupRequired={me.setupRequired} setupAllowed={me.setupAllowed} onDone={loadMe} />;
  }
  return <Main username={me.username} role={me.role ?? 'VIEWER'} reloadMe={loadMe} />;
}

function Main({ username, role, reloadMe }: { username: string; role: Role; reloadMe: () => Promise<void> }) {
  const { pcs, health, notice, clearNotice, pending, failed, send, sendBulk, cancelQueue, refresh } = usePcs();
  const filterState = useFilter();
  // 서버나 MySQL이 끊기면 목록이 옛날 값이므로 제어를 막는다.
  const offline = !health?.dbConnected;
  const isAdmin = role === 'ADMIN';
  const queuedCount = offline ? 0 : (pcs ?? []).filter(pc => pc.queued).length;

  const groups = new Map<number, Device[]>();
  for (const pc of [...(pcs ?? [])].sort((a, b) => a.groupNo - b.groupNo || a.pcNo - b.pcNo)) {
    const device = { ...pc, isOn: pc.status === 'ON', pendingCmd: pending[pc.id]?.cmd ?? (pc.queued ? 'ON' : undefined), failed: pc.id in failed };
    groups.set(pc.groupNo, [...(groups.get(pc.groupNo) ?? []), device]);
  }
  const allChannels: ChannelData[] = [...groups].map(([id, devices]) => ({
    id,
    name: devices[0].channelName,
    devices,
    slots: devices,
  }));
  // 숨긴 PC는 제어할 수 없고, 대시보드에는 자리만 표시한다. 모두 숨긴 채널은 나오지 않는다.
  const channels = allChannels
    .map(c => ({ ...c, devices: c.devices.filter(d => d.enabled) }))
    .filter(c => c.devices.length > 0);
  const hiddenIds = allChannels.filter(c => c.devices.every(d => !d.enabled)).map(c => c.id);

  return (
    <BrowserRouter>
      <UserBar username={username} role={role} reloadMe={reloadMe} />
      <ConnectionStatus health={health} boardIds={channels.map(c => c.id)} hiddenIds={hiddenIds} />
      {queuedCount > 0 && (
        <div role="status" className="flex items-center justify-center gap-4 bg-blue-100 px-4 py-2 text-sm text-blue-900">
          <span>PC를 한 대씩 차례로 켜는 중입니다. {queuedCount}대 남았습니다.</span>
          {isAdmin && (
            <button className="shrink-0 text-sm font-semibold underline" onClick={cancelQueue}>
              남은 PC 켜지 않기
            </button>
          )}
        </div>
      )}
      {notice && (
        <div role="alert" className="flex items-center justify-center gap-4 bg-amber-100 px-4 py-2 text-sm text-amber-900">
          <span>{notice}</span>
          <button className="shrink-0 font-semibold underline" onClick={clearNotice}>
            닫기
          </button>
        </div>
      )}
      {pcs === null ? (
        <div className="min-h-screen flex items-center justify-center text-gray-600">
          {health !== undefined && offline ? 'PC 목록을 불러올 수 없습니다. 연결되면 자동으로 표시됩니다.' : '불러오는 중입니다.'}
        </div>
      ) : (
        <Routes>
          <Route path="/" element={<Dashboard channels={channels} isAdmin={isAdmin} offline={offline} sendBulk={sendBulk} filterState={filterState} />} />
          <Route path="/matrix" element={<ChannelMatrix channels={channels} />} />
          <Route
            path="/schedules"
            element={<Schedules channels={channels} isAdmin={isAdmin} offline={offline} refresh={refresh} />}
          />
          <Route path="/logs" element={<Logs channels={allChannels} />} />
          <Route
            path="/settings"
            element={
              isAdmin ? <Settings channels={allChannels} offline={offline} refresh={refresh} /> : <Navigate to="/" replace />
            }
          />
          <Route
            path="/channel/:id"
            element={<ChannelControl channels={channels} isAdmin={isAdmin} offline={offline} send={send} sendBulk={sendBulk} refresh={refresh} />}
          />
          <Route path="/account" element={<Account username={username} isAdmin={isAdmin} />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      )}
    </BrowserRouter>
  );
}

function UserBar({ username, role, reloadMe }: { username: string; role: Role; reloadMe: () => Promise<void> }) {
  const [error, setError] = useState<string | null>(null);

  const leave = async () => {
    try {
      await logout();
      await reloadMe();
    } catch (e) {
      setError(messageOf(e));
    }
  };

  return (
    <div className="bg-gray-900 px-4 py-2 text-sm text-gray-100 md:px-8">
      <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-end gap-x-4 gap-y-1">
        {error && <span role="alert" className="text-red-300">{error}</span>}
        <span className="min-w-0 truncate">
          {username} · {ROLE_NAME[role]}
        </span>
        <Link to="/account" className="hover:underline">계정</Link>
        <button className="text-sm hover:underline" onClick={leave}>로그아웃</button>
      </div>
    </div>
  );
}

export default App;
