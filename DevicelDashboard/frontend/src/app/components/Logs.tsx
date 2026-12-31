import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { ArrowLeft, RefreshCw } from 'lucide-react';
import { ChannelData } from '../App';
import { fetchLogs, PcLogPage } from '../api';
import LogTable from './LogTable';
import { Button } from './ui/button';
import { Card, CardContent } from './ui/card';

const FILTERS = ['groupNo', 'pcNo', 'type', 'from', 'to'] as const;

const inputClass = 'h-10 w-full rounded-md border border-gray-300 bg-white px-3 text-sm text-gray-900';

/** 명령과 상태 변화 기록. 필터는 주소에 저장되어 새로고침해도 유지된다. */
export default function Logs({ channels }: { channels: ChannelData[] }) {
  const [params, setParams] = useSearchParams();
  const [data, setData] = useState<PcLogPage | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [reload, setReload] = useState(0);

  const query = params.toString();
  useEffect(() => {
    let stale = false; // 필터를 빨리 바꾸면 늦게 온 이전 응답은 버린다.
    setLoading(true);
    fetchLogs(query)
      .then(result => {
        if (stale) return;
        setData(result);
        setError(null);
      })
      .catch(e => {
        if (stale) return;
        setData(null);
        setError(e instanceof Error && e.name === 'Error' ? e.message : '서버에서 기록을 불러오지 못했습니다.');
      })
      .finally(() => {
        if (!stale) setLoading(false);
      });
    return () => {
      stale = true;
    };
  }, [query, reload]);

  const setFilter = (key: string, value: string) => {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key === 'groupNo') next.delete('pcNo');
    next.delete('page');
    setParams(next, { replace: true });
  };

  const goToPage = (page: number) => {
    const next = new URLSearchParams(params);
    next.set('page', String(page));
    setParams(next);
  };

  const channel = channels.find(c => String(c.id) === params.get('groupNo'));
  const filtered = FILTERS.some(key => params.has(key));

  return (
    <div className="min-h-screen bg-gray-50 p-4 md:p-8">
      <div className="max-w-5xl mx-auto space-y-4">
        <div>
          <Button asChild variant="ghost" className="mb-4">
            <Link to="/">
              <ArrowLeft className="mr-2 h-4 w-4" />
              대시보드로
            </Link>
          </Button>
          <div className="flex items-center justify-between gap-4">
            <h1 className="text-3xl font-bold text-gray-900">기록</h1>
            <Button variant="outline" disabled={loading} onClick={() => setReload(n => n + 1)}>
              <RefreshCw className={`mr-2 h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
              새로고침
            </Button>
          </div>
          <p className="mt-1 text-sm text-gray-600">
            "명령"은 ESP32로 보낸 기록이고, "상태"는 PC가 실제로 켜지거나 꺼진 기록입니다. 1년이 지난 기록은 자동으로 지워집니다.
          </p>
        </div>

        <Card>
          <CardContent className="grid grid-cols-2 gap-3 pt-6 md:grid-cols-5">
            <Field label="채널">
              <select
                className={inputClass}
                value={params.get('groupNo') ?? ''}
                onChange={e => setFilter('groupNo', e.target.value)}
              >
                <option value="">전체</option>
                {channels.map(c => (
                  <option key={c.id} value={c.id}>
                    CH{c.id}
                    {c.name && ` · ${c.name}`}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="PC">
              <select
                className={`${inputClass} disabled:bg-gray-100 disabled:text-gray-500`}
                value={params.get('pcNo') ?? ''}
                disabled={!channel}
                onChange={e => setFilter('pcNo', e.target.value)}
              >
                <option value="">{channel ? '전체' : '채널 먼저 선택'}</option>
                {channel?.devices.map(d => (
                  <option key={d.id} value={d.pcNo}>
                    {d.name}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="종류">
              <select
                className={inputClass}
                value={params.get('type') ?? ''}
                onChange={e => setFilter('type', e.target.value)}
              >
                <option value="">전체</option>
                <option value="CMD">명령</option>
                <option value="STATUS">상태</option>
              </select>
            </Field>
            <Field label="시작일">
              <input
                type="date"
                className={inputClass}
                value={params.get('from') ?? ''}
                max={params.get('to') ?? undefined}
                onChange={e => setFilter('from', e.target.value)}
              />
            </Field>
            <Field label="종료일">
              <input
                type="date"
                className={inputClass}
                value={params.get('to') ?? ''}
                min={params.get('from') ?? undefined}
                onChange={e => setFilter('to', e.target.value)}
              />
            </Field>
            {filtered && (
              <button
                className="col-span-full justify-self-start text-sm font-semibold text-blue-700 underline"
                onClick={() => setParams({}, { replace: true })}
              >
                필터 지우기
              </button>
            )}
          </CardContent>
        </Card>

        {error && (
          <div role="alert" className="rounded-md border border-red-300 bg-red-50 px-4 py-3 text-sm text-red-900">
            {error} 새로고침을 눌러 다시 시도하세요.
          </div>
        )}
        {!data && !error && <p className="text-gray-600">불러오는 중입니다.</p>}

        {data && (
          <Card>
            <CardContent className={`pt-6 ${loading ? 'opacity-60' : ''}`}>
              <p className="mb-3 text-sm text-gray-600">총 {data.totalCount.toLocaleString()}건</p>
              {data.items.length === 0 ? (
                <p className="py-8 text-center text-gray-600">
                  {data.totalCount > 0
                    ? '이 페이지에는 기록이 없습니다.'
                    : filtered
                    ? '조건에 맞는 기록이 없습니다.'
                    : '아직 기록이 없습니다.'}
                </p>
              ) : (
                <LogTable logs={data.items} />
              )}
              {(data.totalPages > 1 || data.page > 0) && (
                <div className="mt-4 flex items-center justify-center gap-4 text-sm text-gray-700">
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={loading || data.page === 0}
                    onClick={() => goToPage(Math.max(0, Math.min(data.page, data.totalPages) - 1))}
                  >
                    이전
                  </Button>
                  <span>
                    {data.page + 1} / {data.totalPages}
                  </span>
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={loading || data.page + 1 >= data.totalPages}
                    onClick={() => goToPage(data.page + 1)}
                  >
                    다음
                  </Button>
                </div>
              )}
            </CardContent>
          </Card>
        )}
      </div>
    </div>
  );
}

function Field({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <label className="block space-y-1 text-sm font-medium text-gray-700">
      <span>{label}</span>
      {children}
    </label>
  );
}
