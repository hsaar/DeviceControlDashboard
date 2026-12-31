import { Link, useParams, useNavigate } from 'react-router';
import { ChannelData, Device } from '../App';
import { Pc, PcCommand } from '../api';
import { ArrowLeft, Power, Clock, ShieldCheck, XCircle } from 'lucide-react';
import AutoSwitch from './AutoSwitch';
import BulkControls from './BulkControls';
import { Button } from './ui/button';
import { Card, CardContent, CardHeader, CardTitle } from './ui/card';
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
  /** 조회용 계정이면 false: 버튼을 막는다. */
  isAdmin: boolean;
  offline: boolean;
  send: (pc: Pc, cmd: PcCommand) => void;
  sendBulk: (targets: Pc[], cmd: PcCommand) => void;
  refresh: () => Promise<void>;
}

export default function ChannelControl({
  channels,
  isAdmin,
  offline,
  send,
  sendBulk,
  refresh,
}: ChannelControlProps) {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const channelId = Number(id);
  const channel = Number.isInteger(channelId)
    ? channels.find(c => c.id === channelId)
    : undefined;

  if (!channel) {
    return (
      <div className="min-h-screen flex flex-col items-center justify-center gap-4 text-gray-700">
        <p>없는 채널이거나 모든 PC를 숨긴 채널입니다.</p>
        <Button variant="outline" onClick={() => navigate('/')}>
          대시보드로
        </Button>
      </div>
    );
  }

  const devices = channel.devices;
  const boardOffline = devices.every(device => device.status === 'OFFLINE');

  const canToggle = (device: Device) =>
    isAdmin && !offline && !device.pendingCmd && (device.status === 'ON' || device.status === 'OFF');
  const canForceStop = (device: Device) =>
    isAdmin && !offline && device.pendingCmd !== 'FORCE_OFF' && device.status === 'ON';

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
                  CH{channelId}
                  <span className="font-semibold text-gray-600"> · {channel.name}</span>
                </h1>
                <p className="mt-1 text-sm font-medium text-gray-700 uppercase tracking-wide">
                  Control {devices.length} devices
                </p>
                <Link
                  to={`/logs?groupNo=${channelId}`}
                  className="mt-1 inline-block text-sm text-blue-600 hover:text-blue-800 hover:underline"
                >
                  이 채널의 기록 보기
                </Link>
              </div>

              {isAdmin ? (
                <BulkControls scope={channel.name} devices={devices} offline={offline} sendBulk={sendBulk} />
              ) : (
                <p className="text-sm text-gray-600">조회용 계정은 PC를 제어할 수 없습니다.</p>
              )}
            </div>
        </div>

        {boardOffline && (
          <div role="alert" className="mb-4 rounded-md border border-red-300 bg-red-50 px-4 py-3 text-sm text-red-700">
            이 채널의 ESP32 보드가 연결되어 있지 않아 제어할 수 없습니다. 보드의 전원과 Wi-Fi를 확인하세요.
          </div>
        )}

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
                    {device.protectedPc && (
                      <Badge variant="outline" className="gap-1 border-blue-300 text-blue-700" title="전체 끄기에서 제외">
                        <ShieldCheck className="h-3 w-3" />
                        보호
                      </Badge>
                    )}
                    {device.failed && device.status !== 'OFFLINE' && (
                      <Badge variant="outline" className="border-orange-400 bg-orange-50 text-orange-800">
                        명령 응답 없음
                      </Badge>
                    )}
                    {device.pendingCmd && (
                      <Badge variant="secondary" className="gap-1">
                        <Clock className="h-3 w-3" />
                        {device.queued ? '순서 대기' : device.pendingCmd === 'ON' ? '켜는 중' : '끄는 중'}
                      </Badge>
                    )}
                    <Badge
                      variant={device.isOn ? 'default' : 'outline'}
                      className={
                        device.isOn
                          ? 'bg-green-500 hover:bg-green-600'
                          : device.status === 'OFFLINE'
                          ? 'border-red-300 text-red-600'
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
                        {device.protectedPc ? '예약 시각에 켭니다 (보호 PC라 끄지 않음)' : '예약에 따라 켜고 끕니다'}
                      </p>
                    </div>
                  </div>
                  <AutoSwitch device={device} disabled={!isAdmin || offline} refresh={refresh} />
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
                          onClick={() => send(device, device.isOn ? 'OFF' : 'ON')}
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
                          onClick={() => send(device, 'FORCE_OFF')}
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