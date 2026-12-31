import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { ArrowLeft } from 'lucide-react';
import { ChannelData } from '../App';
import { createSchedule, deleteSchedule, fetchSchedules, Schedule, ScheduleInput, updateSchedule } from '../api';
import AutoSwitch from './AutoSwitch';
import { ErrorText, messageOf } from './Field';
import { Button } from './ui/button';
import { Card, CardContent, CardHeader } from './ui/card';
import { Switch } from './ui/switch';

const POLL_MS = 5000; // 예약이 실행되면 결과가 화면에 나오게 한다.
const DAYS = ['월', '화', '수', '목', '금', '토', '일']; // 서버의 1~7
const NEW: ScheduleInput = { groupNo: null, days: '12345', time: '09:00', cmd: 'ON', enabled: true };
const INPUT = 'h-10 rounded-md border border-gray-300 bg-white px-3 text-sm text-gray-900';

const daysText = (days: string) =>
  days === '1234567' ? '매일' : days === '12345' ? '평일' : days === '67' ? '주말' : [...days].map(d => DAYS[Number(d) - 1]).join(', ');

interface SchedulesProps {
  channels: ChannelData[];
  isAdmin: boolean;
  offline: boolean;
  refresh: () => Promise<void>;
}

export default function Schedules({ channels, isAdmin, offline, refresh }: SchedulesProps) {
  const [schedules, setSchedules] = useState<Schedule[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  /** 추가하거나 고치는 중인 예약. id가 없으면 새 예약 */
  const [editing, setEditing] = useState<{ id?: number; value: ScheduleInput } | null>(null);
  const [deleting, setDeleting] = useState<number | null>(null);

  const load = useCallback(async () => setSchedules(await fetchSchedules()), []);

  useEffect(() => {
    // 끊기면 위쪽 연결 상태에 나온다. 연결되면 다시 불러온다.
    const poll = () => load().catch(() => {});
    poll();
    const timer = window.setInterval(poll, POLL_MS);
    return () => window.clearInterval(timer);
  }, [load]);

  const run = async (action: () => Promise<void>) => {
    setSaving(true);
    setError(null);
    try {
      await action();
      setEditing(null);
      setDeleting(null);
      await load();
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setSaving(false);
    }
  };

  const channelText = (groupNo: number | null) => {
    if (groupNo === null) return '모든 채널';
    const name = channels.find(c => c.id === groupNo)?.name;
    return name && name !== `채널 ${groupNo}` ? `CH${groupNo} ${name}` : `CH${groupNo}`;
  };

  const locked = offline || saving;
  const noAuto = channels.every(c => c.devices.every(d => !d.autoMode));

  return (
    <div className="min-h-screen bg-gray-50 p-4 md:p-8">
      <div className="max-w-3xl mx-auto">
        <Button asChild variant="ghost" className="mb-4">
          <Link to="/">
            <ArrowLeft className="mr-2 h-4 w-4" />
            대시보드로
          </Link>
        </Button>
        <h1 className="text-3xl font-bold text-gray-900">자동 예약</h1>
        <p className="mt-1 mb-6 text-sm text-gray-600">
          정한 요일과 시각에 AUTO MODE를 켠 PC를 켜거나 끕니다. 직접 끈 PC도 켜기 예약 시각이 되면 다시 켜집니다.
          보호 PC는 끄지 않습니다. 그 시각에 서버나 보드가 꺼져 있으면 건너뜁니다.
        </p>

        <Card className="mb-6">
          <CardHeader>
            <div className="flex items-center justify-between gap-3">
              <h2 className="text-xl font-bold text-gray-900">예약</h2>
              {isAdmin && !editing && (
                <Button size="sm" disabled={locked} onClick={() => { setError(null); setEditing({ value: NEW }); }}>
                  예약 추가
                </Button>
              )}
            </div>
          </CardHeader>
          <CardContent>
            {editing && (
              <ScheduleForm
                key={editing.id ?? 'new'}
                initial={editing.value}
                isNew={editing.id === undefined}
                channelOptions={channels.map(c => ({ id: c.id, text: channelText(c.id) }))}
                disabled={locked}
                onCancel={() => { setError(null); setEditing(null); }}
                onSave={value => run(() => (editing.id === undefined ? createSchedule(value) : updateSchedule(editing.id, value)))}
              />
            )}
            {error && <ErrorText>{error}</ErrorText>}
            {noAuto && !!schedules?.length && (
              <p className="mb-2 rounded-md bg-amber-50 px-3 py-2 text-sm text-amber-900">
                AUTO MODE를 켠 PC가 없어 예약이 아무 PC에도 적용되지 않습니다. 아래에서 PC를 켜세요.
              </p>
            )}
            {schedules === null && <p className="text-sm text-gray-600">불러오는 중입니다.</p>}
            {schedules?.length === 0 && !editing && <p className="text-sm text-gray-600">아직 예약이 없습니다.</p>}
            <ul className="divide-y divide-gray-100">
              {schedules?.map(({ id, lastRunAt, lastResult, ...value }) => (
                <li key={id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                  <div className={`min-w-0 flex-1 basis-56 ${value.enabled ? '' : 'opacity-60'}`}>
                    <p className="text-gray-900">
                      <span className="text-lg font-bold tabular-nums">{value.time}</span>{' '}
                      <span className={`font-semibold ${value.cmd === 'ON' ? 'text-green-700' : 'text-gray-700'}`}>
                        {value.cmd === 'ON' ? '켜기' : '끄기'}
                      </span>
                    </p>
                    <p className="text-sm text-gray-700">
                      {daysText(value.days)} · {channelText(value.groupNo)}
                    </p>
                    <p className="text-xs text-gray-600">
                      {lastRunAt ? `마지막 실행 ${lastRunAt.slice(5, 16).replace('T', ' ')}: ${lastResult}` : '아직 실행되지 않음'}
                    </p>
                  </div>
                  <div className="flex shrink-0 items-center gap-2">
                    {isAdmin && deleting === id && (
                      <>
                        <Button size="sm" variant="destructive" disabled={locked} onClick={() => run(() => deleteSchedule(id))}>
                          삭제하기
                        </Button>
                        <Button size="sm" variant="outline" onClick={() => setDeleting(null)}>취소</Button>
                      </>
                    )}
                    {isAdmin && deleting !== id && (
                      <>
                        <Button size="sm" variant="outline" disabled={locked} onClick={() => { setError(null); setEditing({ id, value }); }}>
                          수정
                        </Button>
                        <Button size="sm" variant="outline" disabled={locked} onClick={() => setDeleting(id)}>삭제</Button>
                      </>
                    )}
                    <Switch
                      checked={value.enabled}
                      disabled={!isAdmin || locked}
                      aria-label={`${value.time} 예약 사용`}
                      onCheckedChange={enabled => run(() => updateSchedule(id, { ...value, enabled }))}
                    />
                  </div>
                </li>
              ))}
            </ul>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <h2 className="text-xl font-bold text-gray-900">AUTO MODE</h2>
            <p className="text-sm text-gray-600">예약에 따라 켜고 끌 PC를 고르세요.</p>
          </CardHeader>
          <CardContent className="space-y-4">
            {channels.map(channel => (
              <div key={channel.id}>
                <h3 className="mb-1 text-sm font-semibold text-gray-900">{channelText(channel.id)}</h3>
                <div className="grid grid-cols-1 gap-x-6 gap-y-2 sm:grid-cols-2">
                  {channel.devices.map(device => (
                    <div key={device.id} className="flex items-center justify-between gap-3 text-sm text-gray-700">
                      <span className="flex min-w-0 gap-1">
                        <span className="truncate" title={device.name}>{device.name}</span>
                        {device.protectedPc && <span className="shrink-0 text-blue-700">(보호: 켜기만)</span>}
                      </span>
                      <AutoSwitch device={device} disabled={!isAdmin || offline} refresh={refresh} />
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}

interface ScheduleFormProps {
  initial: ScheduleInput;
  isNew: boolean;
  channelOptions: { id: number; text: string }[];
  disabled: boolean;
  onCancel: () => void;
  onSave: (value: ScheduleInput) => void;
}

function ScheduleForm({ initial, isNew, channelOptions, disabled, onCancel, onSave }: ScheduleFormProps) {
  const [value, setValue] = useState(initial);
  const change = (part: Partial<ScheduleInput>) => setValue(prev => ({ ...prev, ...part }));
  const toggleDay = (day: string) =>
    change({ days: value.days.includes(day) ? value.days.replace(day, '') : [...value.days, day].sort().join('') });

  return (
    <form
      className="mb-4 space-y-3 rounded-lg border border-gray-200 bg-gray-50 p-4"
      onSubmit={e => {
        e.preventDefault();
        onSave(value);
      }}
    >
      <h3 className="font-semibold text-gray-900">{isNew ? '새 예약' : '예약 수정'}</h3>
      <div role="group" aria-label="요일" className="flex flex-wrap gap-1">
        {DAYS.map((name, i) => {
          const selected = value.days.includes(String(i + 1));
          return (
            <button
              key={name}
              type="button"
              aria-pressed={selected}
              onClick={() => toggleDay(String(i + 1))}
              className={`h-10 w-10 rounded-md border text-sm font-semibold ${
                selected ? 'border-gray-900 bg-gray-900 text-white' : 'border-gray-300 bg-white text-gray-700'
              }`}
            >
              {name}
            </button>
          );
        })}
      </div>
      <div className="flex flex-wrap gap-2">
        <input
          type="time"
          required
          aria-label="시각"
          className={INPUT}
          value={value.time}
          onChange={e => change({ time: e.target.value })}
        />
        <select
          aria-label="동작"
          className={INPUT}
          value={value.cmd}
          onChange={e => change({ cmd: e.target.value as ScheduleInput['cmd'] })}
        >
          <option value="ON">켜기</option>
          <option value="OFF">끄기</option>
        </select>
        <select
          aria-label="채널"
          className={`${INPUT} min-w-0 max-w-full`}
          value={value.groupNo ?? ''}
          onChange={e => change({ groupNo: e.target.value ? Number(e.target.value) : null })}
        >
          <option value="">모든 채널</option>
          {value.groupNo !== null && !channelOptions.some(c => c.id === value.groupNo) && (
            <option value={value.groupNo}>CH{value.groupNo} (숨김)</option>
          )}
          {channelOptions.map(c => (
            <option key={c.id} value={c.id}>{c.text}</option>
          ))}
        </select>
      </div>
      <div className="flex gap-2">
        <Button type="submit" size="sm" disabled={disabled || !value.days || !value.time}>저장</Button>
        <Button type="button" size="sm" variant="outline" onClick={onCancel}>취소</Button>
      </div>
    </form>
  );
}
