import { EyeOff, ShieldCheck, TriangleAlert } from 'lucide-react';
import { Device } from '../App';

type Look = 'on' | 'off' | 'protectedOn' | 'protectedOff' | 'offline' | 'failed' | 'unknown' | 'hidden';

const LOOKS: Record<Look, { label: string; className: string; icon?: React.ReactNode }> = {
  on: { label: '켜짐', className: 'border-green-500 bg-green-500' },
  off: { label: '꺼짐', className: 'border-gray-300 bg-gray-300' },
  protectedOn: { label: '보호, 켜짐', className: 'border-blue-600 bg-blue-600 text-white', icon: <ShieldCheck /> },
  protectedOff: { label: '보호, 꺼짐', className: 'border-blue-400 bg-blue-50 text-blue-600', icon: <ShieldCheck /> },
  offline: { label: '보드 끊김', className: 'border-red-600 bg-red-600 text-white', icon: <TriangleAlert /> },
  failed: { label: '명령 응답 없음', className: 'border-orange-400 bg-orange-400 text-gray-900', icon: <TriangleAlert /> },
  unknown: { label: '확인 안 됨', className: 'border-gray-400 bg-white text-gray-600', icon: '?' },
  hidden: { label: '숨김', className: 'border-dashed border-gray-300 bg-transparent text-gray-400', icon: <EyeOff /> },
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

const BOX = 'flex items-center justify-center rounded border text-sm font-bold transition-colors [&_svg]:h-4 [&_svg]:w-4';

/** PC 1대의 상태를 나타내는 사각형. 크기는 className으로 정한다. */
export default function PcSquare({ device, className }: { device: Device; className: string }) {
  const look = lookOf(device);
  const { label, className: color, icon } = LOOKS[look];
  const isError = look === 'offline' || look === 'failed';
  const text = `${device.name}: ${label}${isError && device.protectedPc ? ' (보호 PC)' : ''}`;
  return (
    <div
      role="img"
      aria-label={text}
      title={text}
      className={`${BOX} ${color} ${className} ${device.enabled && device.pendingCmd ? 'animate-pulse' : ''}`}
    >
      {icon}
    </div>
  );
}

export function PcLegend() {
  return (
    <ul aria-label="사각형 색 설명" className="flex flex-wrap gap-x-4 gap-y-2 text-xs text-gray-700">
      {Object.values(LOOKS).map(({ label, className, icon }) => (
        <li key={label} className="flex items-center gap-1.5">
          <span aria-hidden className={`${BOX} ${className} h-5 w-5 text-xs [&_svg]:h-3 [&_svg]:w-3`}>
            {icon}
          </span>
          {label}
        </li>
      ))}
    </ul>
  );
}
