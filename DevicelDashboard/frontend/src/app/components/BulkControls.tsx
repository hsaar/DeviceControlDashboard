import { Device } from '../App';
import { Pc, PcCommand } from '../api';
import { Button } from './ui/button';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from './ui/alert-dialog';

interface BulkControlsProps {
  /** 확인 창에 나오는 범위. 예: "모든 채널", "CH1" */
  scope: string;
  devices: Device[];
  offline: boolean;
  sendBulk: (targets: Pc[], cmd: PcCommand) => void;
}

/** 여러 PC를 한 번에 켜고 끄는 버튼. 끄는 명령은 보호 PC를 제외한다. */
export default function BulkControls({ scope, devices, offline, sendBulk }: BulkControlsProps) {
  const running = offline ? [] : devices.filter(d => d.status === 'ON');
  const canStop = running.filter(d => !d.protectedPc);
  // 켜기 순서를 기다리는 PC는 끄는 명령으로 취소한다.
  const waiting = offline ? [] : devices.filter(d => d.queued && !d.isOn && !d.protectedPc);
  const kept = running.filter(d => d.protectedPc);

  const onTargets = offline ? [] : devices.filter(d => d.status === 'OFF' && !d.pendingCmd);
  const offTargets = [...canStop.filter(d => !d.pendingCmd), ...waiting];
  const forceTargets = [...canStop.filter(d => d.pendingCmd !== 'FORCE_OFF'), ...waiting];

  const waitingText = waiting.length > 0 ? ` 순서를 기다리는 ${waiting.length}대는 켜지 않습니다.` : '';
  const keptText = kept.length > 0 ? ` 보호 PC ${kept.length}대(${kept.map(d => d.name).join(', ')})는 끄지 않습니다.` : '';

  return (
    <div className="flex flex-wrap gap-2">
      <Confirm
        label="전체 켜기"
        title={`${scope}의 PC ${onTargets.length}대를 켤까요?`}
        description="꺼져 있는 PC를 한 대씩 차례로 켭니다. 중간에 멈출 수 있습니다."
        action="켜기"
        disabled={onTargets.length === 0}
        onConfirm={() => sendBulk(onTargets, 'ON')}
      />
      <Confirm
        label="전체 끄기"
        title={`${scope}의 PC ${offTargets.length}대를 끌까요?`}
        description={`켜져 있는 PC를 정상 종료합니다.${waitingText}${keptText}`}
        action="끄기"
        disabled={offTargets.length === 0}
        onConfirm={() => sendBulk(offTargets, 'OFF')}
      />
      <Confirm
        danger
        label="전체 강제 종료"
        title={`${scope}의 PC ${forceTargets.length}대를 강제 종료할까요?`}
        description={`전원 버튼을 5초간 눌러 강제로 끕니다. 저장하지 않은 작업은 사라집니다.${waitingText}${keptText}`}
        action="강제 종료"
        disabled={forceTargets.length === 0}
        onConfirm={() => sendBulk(forceTargets, 'FORCE_OFF')}
      />
    </div>
  );
}

interface ConfirmProps {
  label: string;
  title: string;
  description: string;
  action: string;
  danger?: boolean;
  disabled: boolean;
  onConfirm: () => void;
}

function Confirm({ label, title, description, action, danger = false, disabled, onConfirm }: ConfirmProps) {
  return (
    <AlertDialog>
      <AlertDialogTrigger asChild>
        <Button
          variant="outline"
          disabled={disabled}
          className={`h-10 rounded-md border-2 bg-white px-4 text-sm font-semibold shadow-sm ${
            danger
              ? 'border-red-300 text-red-600 hover:border-red-400 hover:bg-red-100 hover:text-red-700'
              : 'border-gray-300 text-gray-800 hover:border-gray-400 hover:bg-gray-200 hover:text-gray-900'
          }`}
        >
          {label}
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{title}</AlertDialogTitle>
          <AlertDialogDescription>{description}</AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel>취소</AlertDialogCancel>
          {/* 창을 연 뒤 대상이 모두 사라지면 누를 수 없다. */}
          <AlertDialogAction disabled={disabled} className={danger ? 'bg-red-600 hover:bg-red-700' : ''} onClick={onConfirm}>
            {action}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
