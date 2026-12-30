import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router';
import { fetchLogs, PcLog } from '../api';
import LogTable from './LogTable';
import { Card, CardContent } from './ui/card';

const POLL_MS = 2000;
const PAGE_SIZE = 50; // LogController의 PAGE_SIZE와 같아야 한다.
const LOAD_MARGIN_PX = 200; // 바닥에 닿기 전에 미리 불러온다.

/** 최신 목록 앞뒤로 이어 붙인다. 같은 기록은 한 번만, 최신순으로 둔다. */
function merge(a: PcLog[], b: PcLog[]): PcLog[] {
  return [...new Map([...a, ...b].map(log => [log.id, log])).values()].sort((x, y) => y.id - x.id);
}

/** 대시보드 아래의 실시간 기록. 10줄 정도 보이고, 아래로 스크롤하면 이전 기록을 더 불러온다. */
export default function LiveLogs() {
  const [logs, setLogs] = useState<PcLog[] | null>(null);
  const [total, setTotal] = useState(0);
  const [live, setLive] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const loadingRef = useRef(false);

  useEffect(() => {
    let stopped = false;
    let timer: number | undefined;

    const poll = async () => {
      try {
        const latest = await fetchLogs('page=0');
        if (stopped) return;
        setLogs(prev => {
          // 겹치는 기록이 없으면 그 사이에 빠진 기록이 있으므로 새로 시작한다.
          const known = new Set(prev?.map(log => log.id));
          return prev && latest.items.some(log => known.has(log.id)) ? merge(latest.items, prev) : latest.items;
        });
        setTotal(latest.totalCount);
        setLive(true);
      } catch {
        if (stopped) return;
        setLive(false); // 끊긴 곳은 화면 위쪽의 연결 상태가 알려 준다.
      }
      timer = window.setTimeout(poll, POLL_MS);
    };

    poll();
    return () => {
      stopped = true;
      window.clearTimeout(timer);
    };
  }, []);

  const loadMore = async () => {
    if (loadingRef.current || !logs || logs.length >= total) return;
    loadingRef.current = true;
    setLoadingMore(true);
    try {
      const older = await fetchLogs(`page=${Math.floor(logs.length / PAGE_SIZE)}`);
      setLogs(prev => merge(prev ?? [], older.items));
    } catch {
      // 다시 스크롤하면 재시도한다.
    } finally {
      loadingRef.current = false;
      setLoadingMore(false);
    }
  };

  return (
    <section aria-label="실시간 기록" className="mt-10">
      <div className="mb-3 flex items-center justify-between gap-4">
        <h2 className="flex items-center gap-3 text-xl font-bold text-gray-900">
          실시간 기록
          <span className={`text-sm font-medium ${live ? 'text-green-700' : 'text-red-700'}`}>
            {live ? '2초마다 갱신' : '갱신 멈춤'}
          </span>
        </h2>
        <Link to="/logs" className="whitespace-nowrap text-sm text-blue-600 hover:text-blue-800 hover:underline">
          전체 기록 보기
        </Link>
      </div>
      <Card>
        <CardContent className="py-4">
          {!logs || logs.length === 0 ? (
            <p className="py-8 text-center text-sm text-gray-600">
              {logs ? '아직 기록이 없습니다.' : live ? '불러오는 중입니다.' : '기록을 불러올 수 없습니다.'}
            </p>
          ) : (
            // 제목 줄과 기록 10줄 높이. 끝까지 내려도 페이지가 따라 움직이지 않는다.
            <div
              tabIndex={0}
              aria-label="기록 목록"
              className="max-h-[408px] overflow-y-auto overscroll-contain pr-2"
              onScroll={e => {
                const el = e.currentTarget;
                if (el.scrollHeight - el.scrollTop - el.clientHeight < LOAD_MARGIN_PX) loadMore();
              }}
            >
              <LogTable logs={logs} compact />
              <p className="py-2 text-center text-xs text-gray-500">
                {loadingMore ? '이전 기록을 불러오는 중입니다.' : logs.length >= total ? '마지막 기록입니다.' : '아래로 내리면 더 보입니다.'}
              </p>
            </div>
          )}
        </CardContent>
      </Card>
    </section>
  );
}
