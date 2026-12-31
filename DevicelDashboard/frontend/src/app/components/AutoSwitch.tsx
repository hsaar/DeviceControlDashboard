import { useState } from 'react';
import { Device } from '../App';
import { updatePc } from '../api';
import { ErrorText, messageOf } from './Field';
import { Switch } from './ui/switch';

interface AutoSwitchProps {
  device: Device;
  disabled: boolean;
  refresh: () => Promise<void>;
}

/** 켜면 자동 예약에 따라 PC를 켜고 끈다. */
export default function AutoSwitch({ device, disabled, refresh }: AutoSwitchProps) {
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const change = async (autoMode: boolean) => {
    setSaving(true);
    setError(null);
    try {
      await updatePc(device.id, { autoMode });
      await refresh();
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="flex flex-col items-end">
      <Switch
        checked={device.autoMode}
        disabled={disabled || saving}
        onCheckedChange={change}
        aria-label={`${device.name} AUTO MODE`}
      />
      {error && <ErrorText>{error}</ErrorText>}
    </div>
  );
}
