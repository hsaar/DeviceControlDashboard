import { useParams, useNavigate } from 'react-router';
import { ChannelData, Device } from '../App';
import { Pc, PcCommand } from '../api';
import { ArrowLeft, Power, Clock, XCircle } from 'lucide-react';
import { Button } from './ui/button';
import { Card, CardContent, CardHeader, CardTitle } from './ui/card';
import { Switch } from './ui/switch';
import { Badge } from './ui/badge';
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

interface ChannelControlProps {
  channels: ChannelData[];
  offline: boolean;
  send: (targets: Pc[], cmd: PcCommand) => void;
}

export default function ChannelControl({
  channels,
  offline,
  send,
}: ChannelControlProps) {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const channelId = Number(id);
  const channel = Number.isInteger(channelId)
    ? channels.find(c => c.id === channelId)
    : undefined;

  if (!channel) {
    return (
      <div className="min-h-screen flex items-center justify-center">
        <p>Channel not found</p>
      </div>
    );
  }

  const devices = channel.devices;

  const canToggle = (device: Device) =>
    !offline && !device.pendingCmd && device.status !== 'UNKNOWN';
  const canForceStop = (device: Device) =>
    !offline && device.pendingCmd !== 'FORCE_OFF' && device.status !== 'OFF';

  const allOn = devices.every(device => device.isOn);
  const allOff = devices.every(device => !device.isOn);

  // All ON이면 꺼진 PC에만, All OFF면 켜진 PC에만 보낸다.
  const toggleAllTargets = devices.filter(d => canToggle(d) && d.isOn === allOn);
  const forceStopTargets = devices.filter(canForceStop);

  return (
    <div className="min-h-screen bg-gray-50 p-4 md:p-8">
      <div className="max-w-4xl mx-auto">
        {/* Header */}
        <div className="mb-6">
          <Button
            variant="ghost"
            onClick={() => navigate('/')}
            className="mb-4"
          >
            <ArrowLeft className="mr-2 h-4 w-4" />
            Back to Dashboard
          </Button>

            <div className="flex items-center justify-between flex-wrap gap-4">
            <div>
                <h1 className="text-3xl font-extrabold text-gray-900 tracking-tight">
                  Channel {channelId}
                </h1>
                <p className="mt-1 text-sm font-medium text-gray-700 uppercase tracking-wide">
                  Control {devices.length} devices
                </p>
              </div>

              <div className="flex gap-2 flex-wrap">
                <AlertDialog>
                  <AlertDialogTrigger asChild>
                    <Button
                      variant="outline"
                      size="lg"
                      disabled={toggleAllTargets.length === 0}
                      className="w-28 h-10 rounded-md border-2 text-sm font-semibold shadow-sm transition-colors bg-white border-gray-300 text-gray-800 hover:bg-gray-200 hover:border-gray-400 hover:text-gray-900"
                    >
                      {allOn ? 'All OFF' : 'All ON'}
                    </Button>
                  </AlertDialogTrigger>
                  <AlertDialogContent>
                    <AlertDialogHeader>
                      <AlertDialogTitle>
                        {allOn ? '모든 디바이스를 OFF로 전환할까요?' : '모든 디바이스를 ON으로 전환할까요?'}
                      </AlertDialogTitle>
                      <AlertDialogDescription>
                        {allOn
                          ? '현재 채널의 모든 디바이스가 ON 상태입니다. 모두 OFF로 전환합니다.'
                          : allOff
                          ? '현재 채널의 모든 디바이스가 OFF 상태입니다. 모두 ON으로 전환합니다.'
                          : '일부 디바이스만 ON 상태입니다. 꺼져 있는 디바이스를 켭니다.'}
                      </AlertDialogDescription>
                    </AlertDialogHeader>
                    <AlertDialogFooter>
                      <AlertDialogCancel>취소</AlertDialogCancel>
                      <AlertDialogAction onClick={() => send(toggleAllTargets, allOn ? 'OFF' : 'ON')}>
                        확인
                      </AlertDialogAction>
                    </AlertDialogFooter>
                  </AlertDialogContent>
                </AlertDialog>

                <AlertDialog>
                  <AlertDialogTrigger asChild>
                    <Button
                      variant="outline"
                      size="lg"
                      disabled={forceStopTargets.length === 0}
                      className="w-28 h-10 rounded-md border-2 text-sm font-semibold shadow-sm transition-colors bg-white border-red-300 text-red-600 hover:bg-red-100 hover:border-red-400 hover:text-red-700"
                    >
                      Force Stop All
                    </Button>
                  </AlertDialogTrigger>
                  <AlertDialogContent>
                    <AlertDialogHeader>
                      <AlertDialogTitle>모든 디바이스를 긴급 정지할까요?</AlertDialogTitle>
                      <AlertDialogDescription>
                        켜져 있는 모든 PC의 전원 버튼을 5초간 눌러 강제로 끕니다. 저장하지 않은 작업은 사라집니다.
                      </AlertDialogDescription>
                    </AlertDialogHeader>
                    <AlertDialogFooter>
                      <AlertDialogCancel>취소</AlertDialogCancel>
                      <AlertDialogAction
                        className="bg-red-600 hover:bg-red-700"
                        onClick={() => send(forceStopTargets, 'FORCE_OFF')}
                      >
                        긴급 정지
                      </AlertDialogAction>
                    </AlertDialogFooter>
                  </AlertDialogContent>
                </AlertDialog>
            </div>
          </div>
        </div>

        {/* Device Cards */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {devices.map(device => (
            <Card
              key={device.id}
              className={`transition-all ${
                device.isOn ? 'border-green-500 border-2' : ''
              }`}
            >
              <CardHeader>
                <div className="flex items-center justify-between">
                  <CardTitle className="text-xl">{device.name}</CardTitle>
                  <div className="flex items-center gap-2">
                    {device.pendingCmd && (
                      <Badge variant="secondary" className="gap-1">
                        <Clock className="h-3 w-3" />
                        {device.pendingCmd === 'ON' ? '켜는 중' : '끄는 중'}
                      </Badge>
                    )}
                    <Badge
                      variant={device.isOn ? 'default' : 'outline'}
                      className={
                        device.isOn
                          ? 'bg-green-500 hover:bg-green-600'
                          : ''
                      }
                    >
                      {device.status}
                    </Badge>
                  </div>
                </div>
              </CardHeader>
              <CardContent className="space-y-4">
                {/* Auto Mode */}
                <div className="flex items-center justify-between p-4 bg-gray-50 rounded-lg">
                  <div className="flex items-center gap-3">
                    <Clock className="h-5 w-5 text-blue-500" />
                    <div>
                      <p className="text-sm font-semibold text-gray-900 tracking-wide">
                        AUTO MODE
                      </p>
                      <p className="text-xs font-medium text-gray-600">
                        준비 중인 기능입니다
                      </p>
                    </div>
                  </div>
                  <Switch checked={false} disabled aria-label="Auto mode (준비 중)" />
                </div>

                {/* Power Toggle */}
                <div className="flex items-center justify-between p-4 bg-gray-50 rounded-lg">
                  <div className="flex items-center gap-3">
                    <Power
                      className={`h-5 w-5 ${
                        device.isOn ? 'text-green-500' : 'text-gray-400'
                      }`}
                    />
                    <div>
                      <p className="text-sm font-semibold text-gray-900 tracking-wide">
                        POWER
                      </p>
                      <p className="text-xs font-medium text-gray-600">
                        Click to toggle
                      </p>
                    </div>
                  </div>
                  <AlertDialog>
                    <AlertDialogTrigger asChild>
                      <Button
                        variant="outline"
                        size="lg"
                        disabled={!canToggle(device)}
                        className="w-28 h-10 rounded-md border-2 text-sm font-semibold shadow-sm transition-colors bg-white border-gray-300 text-gray-800 hover:bg-gray-200 hover:border-gray-400 hover:text-gray-900"
                      >
                        Click
                      </Button>
                    </AlertDialogTrigger>
                    <AlertDialogContent>
                      <AlertDialogHeader>
                        <AlertDialogTitle>
                          {device.isOn
                            ? `${device.name} 전원을 OFF로 전환할까요?`
                            : `${device.name} 전원을 ON으로 전환할까요?`}
                        </AlertDialogTitle>
                        <AlertDialogDescription>
                          현재 상태를 반대로 전환합니다. 계속 진행하시겠습니까?
                        </AlertDialogDescription>
                      </AlertDialogHeader>
                      <AlertDialogFooter>
                        <AlertDialogCancel>취소</AlertDialogCancel>
                        <AlertDialogAction
                          onClick={() => send([device], device.isOn ? 'OFF' : 'ON')}
                        >
                          확인
                        </AlertDialogAction>
                      </AlertDialogFooter>
                    </AlertDialogContent>
                  </AlertDialog>
                </div>

                {/* Force Stop */}
                <div className="flex items-center justify-between p-4 bg-red-50 rounded-lg">
                  <div className="flex items-center gap-3">
                    <XCircle className="h-5 w-5 text-red-500" />
                    <div>
                      <p className="text-sm font-semibold text-red-700 tracking-wide">
                        FORCE STOP
                      </p>
                      <p className="text-xs font-medium text-red-600">
                        Emergency shutdown
                      </p>
                    </div>
                  </div>
                  <AlertDialog>
                    <AlertDialogTrigger asChild>
                      <Button
                        variant="outline"
                        size="lg"
                        disabled={!canForceStop(device)}
                        className="w-28 h-10 rounded-md border-2 text-sm font-semibold shadow-sm transition-colors bg-white border-red-300 text-red-600 hover:bg-red-100 hover:border-red-400 hover:text-red-700"
                      >
                        STOP
                      </Button>
                    </AlertDialogTrigger>
                    <AlertDialogContent>
                      <AlertDialogHeader>
                        <AlertDialogTitle>
                          {device.name}을(를) 긴급 정지할까요?
                        </AlertDialogTitle>
                        <AlertDialogDescription>
                          전원 버튼을 5초간 눌러 강제로 끕니다. 저장하지 않은 작업은 사라집니다.
                        </AlertDialogDescription>
                      </AlertDialogHeader>
                      <AlertDialogFooter>
                        <AlertDialogCancel>취소</AlertDialogCancel>
                        <AlertDialogAction
                          className="bg-red-600 hover:bg-red-700"
                          onClick={() => send([device], 'FORCE_OFF')}
                        >
                          긴급 정지
                        </AlertDialogAction>
                      </AlertDialogFooter>
                    </AlertDialogContent>
                  </AlertDialog>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      </div>
    </div>
  );
}