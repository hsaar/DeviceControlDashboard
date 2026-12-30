import { useState } from 'react';
import { Link } from 'react-router';
import { ArrowLeft } from 'lucide-react';
import { ChannelData, Device } from '../App';
import { updateChannel, updatePc } from '../api';
import { ErrorText, messageOf } from './Field';
import { Button } from './ui/button';
import { Card, CardContent, CardHeader } from './ui/card';
import { Switch } from './ui/switch';

const MAX_NAME = 30; // 서버의 PcSettingsDto, ChannelSettingsDto와 같아야 한다.

interface SettingsProps {
  /** 숨긴 PC까지 포함한 전체 목록 */
  channels: ChannelData[];
  offline: boolean;
  refresh: () => Promise<void>;
}

export default function Settings({ channels, offline, refresh }: SettingsProps) {
  return (
    <div className="min-h-screen bg-gray-50 p-4 md:p-8">
      <div className="max-w-3xl mx-auto">
        <Button asChild variant="ghost" className="mb-4">
          <Link to="/">
            <ArrowLeft className="mr-2 h-4 w-4" />
            대시보드로
          </Link>
        </Button>
        <h1 className="text-3xl font-bold text-gray-900">설정</h1>
        <p className="mt-1 mb-6 text-sm text-gray-600">
          사용을 끈 PC는 다른 화면에서 숨겨지고 명령도 보낼 수 없습니다. 기록은 지워지지 않습니다.
          보호를 켠 PC는 전체 끄기와 전체 강제 종료에서 제외됩니다.
        </p>

        <div className="space-y-4">
          {channels.map(channel => (
            <Card key={channel.id}>
              <CardHeader>
                <div className="flex flex-wrap items-center gap-3">
                  <h2 className="w-12 shrink-0 text-xl font-bold text-gray-900">CH{channel.id}</h2>
                  <NameForm
                    label={`CH${channel.id} 채널 이름`}
                    saved={channel.name}
                    placeholder="비우면 기본 이름"
                    disabled={offline}
                    save={name => updateChannel(channel.id, { name }).then(refresh)}
                  />
                  <ChannelButtons channel={channel} offline={offline} refresh={refresh} />
                </div>
              </CardHeader>
              <CardContent className="divide-y divide-gray-100">
                {channel.devices.map(device => (
                  <PcRow key={device.id} device={device} offline={offline} refresh={refresh} />
                ))}
              </CardContent>
            </Card>
          ))}
        </div>
      </div>
    </div>
  );
}

/** 저장하는 동안 버튼을 막고, 실패하면 이유를 보여 준다. */
function useSave(refresh: () => Promise<void>) {
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const run = async (request: () => Promise<void>) => {
    setSaving(true);
    setError(null);
    try {
      await request();
      await refresh();
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setSaving(false);
    }
  };
  return { saving, error, run };
}

function ChannelButtons({ channel, offline, refresh }: { channel: ChannelData; offline: boolean; refresh: () => Promise<void> }) {
  const { saving, error, run } = useSave(refresh);
  const setAll = (enabled: boolean) => run(() => updateChannel(channel.id, { enabled }));

  return (
    <div className="w-full sm:w-auto">
      <div className="flex gap-2">
        <Button
          variant="outline"
          size="sm"
          disabled={offline || saving || channel.devices.every(d => d.enabled)}
          onClick={() => setAll(true)}
        >
          모두 사용
        </Button>
        <Button
          variant="outline"
          size="sm"
          disabled={offline || saving || channel.devices.every(d => !d.enabled)}
          onClick={() => setAll(false)}
        >
          모두 숨김
        </Button>
      </div>
      {error && <ErrorText>{error}</ErrorText>}
    </div>
  );
}

function PcRow({ device, offline, refresh }: { device: Device; offline: boolean; refresh: () => Promise<void> }) {
  const { saving, error, run } = useSave(refresh);

  return (
    <div className="py-3">
      <div className="flex flex-wrap items-center gap-3">
        <div className="flex min-w-0 flex-1 basis-60 items-center gap-3">
          <span className="w-12 shrink-0 text-sm font-medium text-gray-600">{device.pcNo}번</span>
          <NameForm
            label={`CH${device.groupNo} ${device.pcNo}번 PC 이름`}
            saved={device.name}
            placeholder="PC 이름"
            required
            disabled={offline}
            save={name => updatePc(device.id, { name }).then(refresh)}
          />
        </div>
        <div className="flex shrink-0 gap-4">
          <label className="flex items-center gap-2 text-sm text-gray-700">
            <Switch
              checked={device.protectedPc}
              disabled={offline || saving}
              onCheckedChange={protectedPc => run(() => updatePc(device.id, { protectedPc }))}
            />
            보호
          </label>
          <label className="flex items-center gap-2 text-sm text-gray-700">
            <Switch
              checked={device.enabled}
              disabled={offline || saving}
              onCheckedChange={enabled => run(() => updatePc(device.id, { enabled }))}
            />
            <span className="w-8">{device.enabled ? '사용' : '숨김'}</span>
          </label>
        </div>
      </div>
      {error && <ErrorText>{error}</ErrorText>}
    </div>
  );
}

interface NameFormProps {
  label: string;
  saved: string;
  placeholder: string;
  required?: boolean;
  disabled: boolean;
  save: (name: string) => Promise<void>;
}

/** 이름을 고치면 저장 버튼이 나온다. 고치는 중에는 2초마다 오는 목록이 입력을 덮어쓰지 않는다. */
function NameForm({ label, saved, placeholder, required = false, disabled, save }: NameFormProps) {
  const [draft, setDraft] = useState<string | null>(null); // null: 고치지 않음
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const value = draft ?? saved;
  const changed = value.trim() !== saved;

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!changed || disabled || saving || (required && !value.trim())) return;
    setSaving(true);
    setError(null);
    try {
      await save(value.trim());
      setDraft(null);
    } catch (err) {
      setError(messageOf(err));
    } finally {
      setSaving(false);
    }
  };

  const cancel = () => {
    setDraft(null);
    setError(null);
  };

  return (
    <form onSubmit={submit} className="min-w-0 flex-1">
      <div className="flex flex-wrap items-center gap-2">
        <input
          aria-label={label}
          className="h-10 min-w-0 flex-1 basis-32 rounded-md border border-gray-300 bg-white px-3 text-sm text-gray-900 disabled:bg-gray-100"
          value={value}
          placeholder={placeholder}
          maxLength={MAX_NAME}
          disabled={disabled || saving}
          onChange={e => setDraft(e.target.value)}
          onKeyDown={e => {
            if (e.key === 'Escape') cancel();
          }}
        />
        {changed && (
          <div className="flex gap-2">
            <Button type="submit" size="sm" disabled={disabled || saving || (required && !value.trim())}>
              {saving ? '저장 중' : '저장'}
            </Button>
            <Button type="button" size="sm" variant="outline" disabled={saving} onClick={cancel}>
              취소
            </Button>
          </div>
        )}
      </div>
      {error && <ErrorText>{error}</ErrorText>}
    </form>
  );
}
