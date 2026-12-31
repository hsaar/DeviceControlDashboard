import { Device } from '../App';

type Look = 'on' | 'off' | 'protectedOn' | 'protectedOff' | 'offline' | 'failed' | 'unknown' | 'hidden';

const LOOKS: Record<Look, { label: string; className: string }> = {
  on: { label: '켜짐', className: 'bg-green-500' },
  off: { label: '꺼짐', className: 'bg-gray-300' },
  protectedOn: { label: '보호, 켜짐', className: 'bg-blue-500' },
  protectedOff: { label: '보호, 꺼짐', className: 'bg-blue-200' },
  offline: { label: '보드 끊김', className: 'bg-red-500' },
  failed: { label: '명령 응답 없음', className: 'bg-orange-400' },
  unknown: { label: '확인 안 됨', className: 'border border-gray-400 bg-white' },
  hidden: { label: '숨김', className: 'border border-dashed border-gray-400' },
};

/** 오류는 보호 표시보다 먼저 보여 준다. */
function lookOf(device: Device): Look {
  if (!device.enabled) return 'hidden';
  if (device.status === 'OFFLINE') return 'offline';
  if (device.failed) return 'failed';
  if (device.status === 'UNKNOWN') return 'unknown';
  if (device.protectedPc) return device.isOn ? 'protectedOn' : 'protectedOff';
  return device.isOn ? 'on' : 'off';
}

/** PC 1대의 상태를 나타내는 사각형. 크기는 className으로 정한다. */
export default function PcSquare({ device, className }: { device: Device; className: string }) {
  const look = lookOf(device);
  const { label, className: color } = LOOKS[look];
  const isError = look === 'offline' || look === 'failed';
  const text = `${device.name}: ${label}${isError && device.protectedPc ? ' (보호 PC)' : ''}`;
  return (
    <div
      role="img"
      aria-label={text}
      title={text}
      className={`rounded transition-colors ${color} ${className} ${device.enabled && device.pendingCmd ? 'animate-pulse' : ''}`}
    />
  );
}

export function PcLegend() {
  return (
    <ul aria-label="사각형 색 설명" className="flex flex-wrap gap-x-4 gap-y-2 text-xs text-gray-700">
      {Object.values(LOOKS).map(({ label, className }) => (
        <li key={label} className="flex items-center gap-1.5">
          <span aria-hidden className={`h-3 w-3 rounded-sm ${className}`} />
          {label}
        </li>
      ))}
    </ul>
  );
}
