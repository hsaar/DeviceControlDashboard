import { PcLog } from '../api';

const TEXT: Record<string, { label: string; color: string }> = {
  'STATUS:ON': { label: '켜짐', color: 'text-green-700' },
  'STATUS:OFF': { label: '꺼짐', color: 'text-gray-700' },
  'CMD:ON': { label: '켜기', color: 'text-green-700' },
  'CMD:OFF': { label: '끄기', color: 'text-gray-700' },
  'CMD:FORCE_OFF': { label: '강제 종료', color: 'text-red-700' },
};

interface LogTableProps {
  logs: PcLog[];
  /** 좁은 영역용: 연도를 빼고, 스크롤해도 제목 줄이 위에 남는다. */
  compact?: boolean;
}

export default function LogTable({ logs, compact = false }: LogTableProps) {
  return (
    <table className="w-full text-left text-sm">
      <thead className={`text-gray-600 ${compact ? 'sticky top-0 bg-white shadow-[0_1px_0_#d1d5db]' : 'border-b border-gray-300'}`}>
        <tr>
          <th className="py-2 pr-3 font-semibold">시각</th>
          <th className="py-2 pr-3 font-semibold">PC</th>
          <th className="py-2 pr-3 font-semibold">종류</th>
          <th className="py-2 font-semibold">내용</th>
        </tr>
      </thead>
      <tbody>
        {logs.map(log => (
          <Row key={log.id} log={log} compact={compact} />
        ))}
      </tbody>
    </table>
  );
}

function Row({ log, compact }: { log: PcLog; compact: boolean }) {
  const text = TEXT[`${log.eventType}:${log.value}`] ?? { label: log.value, color: 'text-gray-700' };
  return (
    <tr className="border-b border-gray-100">
      <td className="py-2 pr-3 tabular-nums text-gray-700 sm:whitespace-nowrap">
        {log.createdAt ? (
          <>
            <span className="whitespace-nowrap">{log.createdAt.slice(compact ? 5 : 0, 10)}</span>{' '}
            <span className="whitespace-nowrap">{log.createdAt.slice(11, 19)}</span>
          </>
        ) : (
          '-'
        )}
      </td>
      <td className="py-2 pr-3 text-gray-900">
        {log.groupNo === null ? '삭제된 PC' : `CH${log.groupNo} · ${log.name}`}
      </td>
      <td className="whitespace-nowrap py-2 pr-3">
        <span
          className={`rounded px-2 py-0.5 text-xs font-semibold ${
            log.eventType === 'CMD' ? 'bg-blue-100 text-blue-800' : 'bg-gray-200 text-gray-800'
          }`}
        >
          {log.eventType === 'CMD' ? '명령' : '상태'}
        </span>
      </td>
      <td className={`whitespace-nowrap py-2 font-semibold ${text.color}`}>
        {text.label}
        {log.username && <span className="ml-2 font-normal text-gray-600 max-sm:ml-0 max-sm:block">{log.username}</span>}
      </td>
    </tr>
  );
}
