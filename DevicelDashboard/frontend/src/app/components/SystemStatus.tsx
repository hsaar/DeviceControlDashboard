import { ReactNode, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { ArrowLeft } from 'lucide-react';
import { ChannelData } from '../App';
import {
  BoardState,
  CONNECTION_LOG_COUNT,
  ConnectionLog,
  fetchConnectionLogs,
  fetchStatus,
  Health,
  StatusTarget,
  SystemStatus as Status,
} from '../api';
import { messageOf } from './Field';
import { Button } from './ui/button';
import { Card, CardContent } from './ui/card';

const REFRESH_MS = 5000;

const STATE: Record<BoardState, { text: string; color: string }> = {
  ONLINE: { text: '연결됨', color: 'bg-green-100 text-green-800' },
  OFFLINE: { text: '끊김', color: 'bg-red-600 text-white' },
  UNKNOWN: { text: '확인 불가', color: 'bg-gray-200 text-gray-700' },
};

const nameOf = (groupNo: number) => (groupNo === 0 ? 'Mosquitto' : `보드 ${groupNo}`);
const dateTime = (time: string) => `${time.slice(0, 10)} ${time.slice(11, 19)}`;

const signalText = (rssi: number) => (rssi >= -60 ? '좋음' : rssi >= -70 ? '보통' : '약함');

function duration(from: string, to: string): string {
  const minutes = Math.max(0, Math.floor((Date.parse(to) - Date.parse(from)) / 60_000));
  if (minutes < 1) return '몇 초';
  if (minutes < 60) return `${minutes}분`;
  const hours = Math.floor(minutes / 60);
  return hours < 24 ? `${hours}시간 ${minutes % 60}분` : `${Math.floor(hours / 24)}일 ${hours % 24}시간`;
}

/** 서버, Mosquitto, 보드가 언제부터 연결되거나 끊겼는지와 지난 이력 */
export default function SystemStatus({ channels, health }: { channels: ChannelData[]; health: Health | null | undefined }) {
  const [status, setStatus] = useState<Status | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let stopped = false;
    let timer: number;
    const load = async () => {
      try {
        const result = await fetchStatus();
        if (stopped) return;
        setStatus(result);
        setError(null);
      } catch (e) {
        if (stopped) return;
        setError(messageOf(e));
      }
      timer = window.setTimeout(load, REFRESH_MS);
    };
    load();
    return () => {
      stopped = true;
      window.clearTimeout(timer);
    };
  }, []);

  return (
    <div className="min-h-screen bg-gray-50 p-4 md:p-8">
      <div className="mx-auto max-w-5xl space-y-4">
        <div>
          <Button asChild variant="ghost" className="mb-4">
            <Link to="/">
              <ArrowLeft className="mr-2 h-4 w-4" />
              대시보드로
            </Link>
          </Button>
          <h1 className="text-3xl font-bold text-gray-900">시스템 상태</h1>
          <p className="mt-1 text-sm text-gray-600">
            언제부터 연결되어 있는지와 끊긴 이력을 봅니다. 5초마다 새로 확인합니다.
          </p>
        </div>

        {error && (
          <div role="alert" className="rounded-md border border-red-300 bg-red-50 px-4 py-3 text-sm text-red-900">
            {error} {status ? '아래는 마지막으로 받은 값입니다.' : '연결되면 자동으로 표시됩니다.'}
          </div>
        )}
        {!status && !error && <p className="text-gray-600">불러오는 중입니다.</p>}

        {status && (
          <>
            <Card>
              <CardContent className="grid gap-4 pt-6 sm:grid-cols-2">
                <Info label="서버를 켠 시각">
                  {dateTime(status.startedAt)}
                  <Sub>{duration(status.startedAt, status.now)}째 실행 중</Sub>
                </Info>
                <Info label="마지막 DB 백업">
                  {status.lastBackupAt ? dateTime(status.lastBackupAt) : '아직 없음'}
                  {health?.backupFailed ? (
                    <span className="block text-sm font-semibold text-red-700">최근 백업에 실패했습니다.</span>
                  ) : (
                    status.lastBackupAt && <Sub>{duration(status.lastBackupAt, status.now)} 전</Sub>
                  )}
                </Info>
              </CardContent>
            </Card>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              {status.targets.map(t => (
                <Target key={t.groupNo} target={t} now={status.now} channel={channels.find(c => c.id === t.groupNo)} />
              ))}
            </div>
            <p className="text-sm text-gray-600">
              Wi-Fi 신호가 보이는 보드는 1분마다 메시지를 보내고, 전원이 갑자기 꺼지면 1분 안에 끊김으로 바뀝니다. 신호가
              보이지 않으면 예전 펌웨어입니다. 이때는 마지막 메시지가 오래되어도 정상이고, 끊김으로 바뀌기까지 몇 분 걸립니다.
            </p>
          </>
        )}

        <History groupNos={status?.targets.map(t => t.groupNo) ?? []} />
      </div>
    </div>
  );
}

function Target({ target: t, now, channel }: { target: StatusTarget; now: string; channel?: ChannelData }) {
  const state = STATE[t.state];
  const customName = channel && channel.name !== `채널 ${channel.id}` ? channel.name : null;
  return (
    <Card>
      <CardContent className="space-y-3 pt-6">
        <div className="flex items-center justify-between gap-3">
          <h2 className="min-w-0 truncate text-lg font-semibold text-gray-900" title={customName ?? undefined}>
            {nameOf(t.groupNo)}
            {customName && <span className="ml-2 text-sm font-normal text-gray-600">{customName}</span>}
          </h2>
          <span className={`shrink-0 rounded px-2 py-1 text-sm font-semibold ${state.color}`}>{state.text}</span>
        </div>
        <Info label={t.state === 'OFFLINE' ? '끊긴 시각' : '연결된 시각'}>
          {t.since ? (
            <>
              {dateTime(t.since)}
              {t.checkedLater && ' 이전'}
              <Sub>
                {duration(t.since, now)}
                {t.checkedLater ? ' 넘게 ' : '째 '}
                {t.state === 'OFFLINE' ? '끊겨 있음' : '연결 중'}
              </Sub>
            </>
          ) : (
            '알 수 없음'
          )}
        </Info>
        {t.groupNo !== 0 && (
          <Info label="마지막 메시지">
            {t.lastMessageAt ? dateTime(t.lastMessageAt) : '서버를 켠 뒤 받은 메시지 없음'}
          </Info>
        )}
        {t.rssi != null && (
          <Info label="Wi-Fi 신호">
            <span className={t.rssi < -70 ? 'font-semibold text-red-700' : ''}>
              {signalText(t.rssi)} ({t.rssi} dBm)
            </span>
          </Info>
        )}
        <Info label="최근 7일 동안 끊긴 횟수">
          <span className={t.recentDrops > 0 ? 'font-semibold text-red-700' : ''}>{t.recentDrops}번</span>
        </Info>
      </CardContent>
    </Card>
  );
}

function Info({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <div className="text-sm text-gray-600">{label}</div>
      <div className="tabular-nums text-gray-900">{children}</div>
    </div>
  );
}

const Sub = ({ children }: { children: ReactNode }) => <span className="block text-sm text-gray-600">{children}</span>;

function History({ groupNos }: { groupNos: number[] }) {
  const [groupNo, setGroupNo] = useState('');
  return (
    <Card>
      <CardContent className="pt-6">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-lg font-semibold text-gray-900">연결 이력</h2>
          <select
            aria-label="이력을 볼 대상"
            className="h-10 rounded-md border border-gray-300 bg-white px-3 text-sm text-gray-900"
            value={groupNo}
            onChange={e => setGroupNo(e.target.value)}
          >
            <option value="">전체</option>
            {groupNos.map(id => (
              <option key={id} value={id}>
                {nameOf(id)}
              </option>
            ))}
          </select>
        </div>
        <HistoryList key={groupNo} groupNo={groupNo} />
      </CardContent>
    </Card>
  );
}

function HistoryList({ groupNo }: { groupNo: string }) {
  const [logs, setLogs] = useState<ConnectionLog[] | null>(null);
  const [hasMore, setHasMore] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const merge = (added: ConnectionLog[]) =>
    setLogs(old => [...new Map([...(old ?? []), ...added].map(l => [l.id, l])).values()].sort((a, b) => b.id - a.id));

  useEffect(() => {
    let stopped = false;
    let first = true;
    let timer: number;
    const load = async () => {
      try {
        const latest = await fetchConnectionLogs(groupNo);
        if (stopped) return;
        merge(latest);
        if (first) setHasMore(latest.length === CONNECTION_LOG_COUNT);
        first = false;
        setError(null);
      } catch (e) {
        if (stopped) return;
        setError(messageOf(e));
      }
      timer = window.setTimeout(load, REFRESH_MS);
    };
    load();
    return () => {
      stopped = true;
      window.clearTimeout(timer);
    };
  }, [groupNo]);

  const loadMore = async () => {
    if (!logs?.length) return;
    setLoading(true);
    try {
      const older = await fetchConnectionLogs(groupNo, logs[logs.length - 1].id);
      merge(older);
      setHasMore(older.length === CONNECTION_LOG_COUNT);
      setError(null);
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setLoading(false);
    }
  };

  return (
    <>
      {error && <p role="alert" className="mb-2 text-sm text-red-700">{error}</p>}
      {!logs && !error && <p className="text-sm text-gray-600">불러오는 중입니다.</p>}
      {logs?.length === 0 && <p className="py-6 text-center text-gray-600">아직 이력이 없습니다.</p>}
      {logs && logs.length > 0 && (
        <table className="w-full text-left text-sm">
          <thead className="border-b border-gray-300 text-gray-600">
            <tr>
              <th className="py-2 pr-3 font-semibold">시각</th>
              <th className="py-2 pr-3 font-semibold">대상</th>
              <th className="py-2 font-semibold">내용</th>
            </tr>
          </thead>
          <tbody>
            {logs.map(l => (
              <tr key={l.id} className="border-b border-gray-100">
                <td className="py-2 pr-3 tabular-nums text-gray-700 sm:whitespace-nowrap">
                  <span className="whitespace-nowrap">{l.createdAt.slice(0, 10)}</span>{' '}
                  <span className="whitespace-nowrap">{l.createdAt.slice(11, 19)}</span>
                </td>
                <td className="whitespace-nowrap py-2 pr-3 text-gray-900">{nameOf(l.groupNo)}</td>
                <td className={`py-2 font-semibold ${l.online ? 'text-green-700' : 'text-red-700'}`}>
                  {l.online ? '연결됨' : '끊김'}
                  {l.checkedLater && (
                    <span className="ml-2 font-normal text-gray-600 max-sm:ml-0 max-sm:block">이 시각에 확인함</span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {logs && logs.some(l => l.checkedLater) && (
        <p className="mt-3 text-sm text-gray-600">
          "이 시각에 확인함"은 서버가 꺼져 있거나 Mosquitto와 끊긴 동안 바뀌어 정확한 시각을 모르는 이력입니다.
        </p>
      )}
      {hasMore && (
        <div className="mt-4 text-center">
          <Button variant="outline" size="sm" disabled={loading} onClick={loadMore}>
            이전 이력 더 보기
          </Button>
        </div>
      )}
    </>
  );
}
