import { BrowserRouter, Routes, Route, Navigate } from 'react-router';
import Dashboard from './components/Dashboard';
import ChannelControl from './components/ChannelControl';
import ChannelMatrix from './components/ChannelMatrix';
import { Pc, PcCommand } from './api';
import { usePcs } from './usePcs';

export interface Device extends Pc {
  isOn: boolean;
  /** 보냈지만 아직 상태에 반영되지 않은 명령 */
  pendingCmd?: PcCommand;
}

/** ESP32 한 대가 담당하는 PC 묶음 (DB의 group_no) */
export interface ChannelData {
  id: number;
  devices: Device[];
}

function App() {
  const { pcs, offline, notice, clearNotice, pending, send } = usePcs();

  const groups = new Map<number, Device[]>();
  for (const pc of [...(pcs ?? [])].sort((a, b) => a.groupNo - b.groupNo || a.pcNo - b.pcNo)) {
    const device = { ...pc, isOn: pc.status === 'ON', pendingCmd: pending[pc.id]?.cmd };
    groups.set(pc.groupNo, [...(groups.get(pc.groupNo) ?? []), device]);
  }
  const channels: ChannelData[] = [...groups].map(([id, devices]) => ({ id, devices }));

  return (
    <BrowserRouter>
      {offline && (
        <div role="alert" className="bg-red-600 px-4 py-2 text-center text-sm font-medium text-white">
          서버에 연결할 수 없습니다. 표시된 상태는 마지막으로 받은 값입니다.
        </div>
      )}
      {notice && (
        <div role="alert" className="flex items-center justify-center gap-4 bg-amber-100 px-4 py-2 text-sm text-amber-900">
          <span>{notice}</span>
          <button className="font-semibold underline" onClick={clearNotice}>
            닫기
          </button>
        </div>
      )}
      {pcs === null ? (
        <div className="min-h-screen flex items-center justify-center text-gray-600">
          {offline ? '서버 연결을 기다리는 중입니다.' : '불러오는 중입니다.'}
        </div>
      ) : (
        <Routes>
          <Route path="/" element={<Dashboard channels={channels} offline={offline} />} />
          <Route path="/matrix" element={<ChannelMatrix channels={channels} />} />
          <Route
            path="/channel/:id"
            element={<ChannelControl channels={channels} offline={offline} send={send} />}
          />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      )}
    </BrowserRouter>
  );
}

export default App;
