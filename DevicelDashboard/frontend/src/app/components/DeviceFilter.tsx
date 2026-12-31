import { useState } from 'react';
import { Device } from '../App';

export type FilterKey = 'on' | 'off' | 'error' | 'unknown' | 'protected' | 'auto';

const FILTERS: Record<FilterKey, { label: string; color: string; test: (d: Device) => boolean }> = {
  on: { label: '켜짐', color: 'text-green-600', test: d => d.status === 'ON' },
  off: { label: '꺼짐', color: 'text-gray-700', test: d => d.status === 'OFF' },
  error: { label: '오류', color: 'text-red-600', test: d => d.status === 'OFFLINE' || d.failed },
  unknown: { label: '확인 안 됨', color: 'text-gray-700', test: d => d.status === 'UNKNOWN' },
  protected: { label: '보호', color: 'text-blue-600', test: d => d.protectedPc },
  auto: { label: '자동', color: 'text-gray-700', test: d => d.autoMode },
};

export interface FilterState {
  filter: FilterKey | null;
  setFilter: (filter: FilterKey | null) => void;
  query: string;
  setQuery: (query: string) => void;
}

/** 채널 화면에 다녀와도 유지되도록 App에서 부른다. */
export function useFilter(): FilterState {
  const [filter, setFilter] = useState<FilterKey | null>(null);
  const [query, setQuery] = useState('');
  return { filter, setFilter, query, setQuery };
}

const normalize = (text: string) => text.toLowerCase().replace(/ /g, '');

/** 숨긴 PC는 찾지 않는다. 검색어는 PC 이름, 채널 이름, "CH1", "1-3" 같은 번호와 비교한다. */
export function matches(device: Device, filter: FilterKey | null, query: string): boolean {
  if (!device.enabled || (filter && !FILTERS[filter].test(device))) return false;
  const { name, channelName, groupNo, pcNo } = device;
  return normalize([name, channelName, `CH${groupNo}`, `${groupNo}-${pcNo}`].join('\n')).includes(normalize(query));
}

interface DeviceFilterProps extends FilterState {
  devices: Device[];
}

/** 상태별 대수와 검색. 대수를 누르면 그 상태의 PC만 골라 본다. */
export default function DeviceFilter({ devices, filter, setFilter, query, setQuery }: DeviceFilterProps) {
  const button = (key: FilterKey | null, label: string, color: string, count: number) => (
    <button
      key={label}
      aria-pressed={filter === key}
      onClick={() => setFilter(filter === key ? null : key)}
      className={`rounded-lg border bg-white px-3 py-2 text-left transition-colors hover:bg-gray-100 ${
        filter === key ? 'border-gray-900 ring-1 ring-gray-900' : 'border-gray-200'
      }`}
    >
      <span className="block text-xs text-gray-600">{label}</span>
      <span className={`block text-xl font-bold ${count === 0 ? 'text-gray-500' : color}`}>{count}</span>
    </button>
  );

  return (
    <div className="mb-4 space-y-3">
      <div role="group" aria-label="상태별 PC 수" className="grid grid-cols-3 gap-2 md:grid-cols-7">
        {button(null, '전체', 'text-gray-900', devices.length)}
        {(Object.keys(FILTERS) as FilterKey[]).map(key => {
          const { label, color, test } = FILTERS[key];
          return button(key, label, color, devices.filter(test).length);
        })}
      </div>
      <input
        type="search"
        aria-label="PC 검색"
        placeholder="PC 이름, 채널 이름, 번호(1-3)로 검색"
        value={query}
        onChange={e => setQuery(e.target.value)}
        className="h-10 w-full rounded-md border border-gray-300 bg-white px-3 text-sm text-gray-900 md:max-w-sm"
      />
    </div>
  );
}
