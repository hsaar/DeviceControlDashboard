import { Link } from 'react-router';
import { ChannelData } from '../App';
import { Wifi, WifiOff } from 'lucide-react';
import { Pc, PcCommand } from '../api';
import BulkControls from './BulkControls';
import DeviceFilter, { FilterState, matches } from './DeviceFilter';
import LiveLogs from './LiveLogs';
import PcSquare, { PcLegend } from './PcSquare';
import { Card, CardContent, CardHeader, CardTitle } from './ui/card';

interface DashboardProps {
  channels: ChannelData[];
  /** 조회용 계정이면 false: 제어와 설정 버튼을 숨긴다. */
  isAdmin: boolean;
  offline: boolean;
  sendBulk: (targets: Pc[], cmd: PcCommand) => void;
  filterState: FilterState;
}

export default function Dashboard({ channels, isAdmin, offline, sendBulk, filterState }: DashboardProps) {
  const devices = channels.flatMap(c => c.devices);

  const { filter, setFilter, query, setQuery } = filterState;
  const found = devices.filter(d => matches(d, filter, query));
  const isFiltered = filter !== null || query.trim() !== '';
  const shown = isFiltered ? channels.filter(c => found.some(d => d.groupNo === c.id)) : channels;

  const getChannelStatus = (channel: ChannelData) => {
    const onDevices = channel.devices.filter(d => d.isOn).length;
    return { onDevices, totalDevices: channel.devices.length };
  };

  return (
    <div className="min-h-screen bg-gray-50 p-4 md:p-8">
      <div className="max-w-7xl mx-auto">
        <div className="mb-8">
          <div className="flex flex-col gap-3 md:flex-row md:items-center md:justify-between md:gap-4">
            <div>
              <h1 className="text-2xl sm:text-3xl md:text-4xl font-bold text-gray-900 mb-1">
                ESP32 Device Controller
              </h1>
              <p className="text-gray-600">
                {channels.length} Channels · {devices.length} Devices
              </p>
            </div>
            <nav className="flex flex-wrap items-end gap-x-5 md:flex-nowrap md:gap-4">
              {isAdmin && (
                <Link
                  to="/settings"
                  className="py-1.5 text-sm md:py-0 text-blue-600 hover:text-blue-800 hover:underline whitespace-nowrap"
                >
                  설정
                </Link>
              )}
              <Link
                to="/schedules"
                className="py-1.5 text-sm md:py-0 text-blue-600 hover:text-blue-800 hover:underline whitespace-nowrap"
              >
                자동 예약
              </Link>
              <Link
                to="/logs"
                className="py-1.5 text-sm md:py-0 text-blue-600 hover:text-blue-800 hover:underline whitespace-nowrap"
              >
                기록 보기
              </Link>
              <Link
                to="/status"
                className="py-1.5 text-sm md:py-0 text-blue-600 hover:text-blue-800 hover:underline whitespace-nowrap"
              >
                시스템 상태
              </Link>
              <Link
                to="/matrix"
                className="py-1.5 text-sm md:py-0 text-blue-600 hover:text-blue-800 hover:underline whitespace-nowrap"
              >
                Auto On 디바이스 매트릭스 보기
              </Link>
            </nav>
          </div>
        </div>

        {isAdmin && channels.length > 0 && (
          <div className="mb-6">
            <BulkControls
              scope="모든 채널"
              devices={devices}
              offline={offline}
              sendBulk={sendBulk}
            />
          </div>
        )}

        {channels.length === 0 && (
          <p className="text-gray-600">
            표시할 PC가 없습니다. 설정에서 사용할 PC를 켜세요.
          </p>
        )}

        {channels.length > 0 && (
          <DeviceFilter devices={devices} {...filterState} />
        )}

        {isFiltered && channels.length > 0 && (
          <p role="status" className="mb-4 text-sm text-gray-700">
            {found.length > 0 ? `PC ${found.length}대를 찾았습니다.` : '조건에 맞는 PC가 없습니다.'}{' '}
            <button
              className="text-sm font-semibold text-blue-600 hover:underline"
              onClick={() => {
                setFilter(null);
                setQuery('');
              }}
            >
              모두 보기
            </button>
          </p>
        )}

        <div className="grid grid-cols-2 md:grid-cols-5 gap-4">
          {shown.map(channel => {
            const { onDevices, totalDevices } = getChannelStatus(channel);
            const allOn = onDevices === totalDevices;
            const allOff = onDevices === 0;
            const boardOffline = channel.devices.every(d => d.status === 'OFFLINE');
            const unknown = channel.devices.every(d => d.status === 'UNKNOWN');

            return (
              <Link
                key={channel.id}
                to={`/channel/${channel.id}`}
                className="block transition-transform hover:scale-105"
              >
                <Card className="h-full cursor-pointer hover:shadow-lg transition-shadow">
                  <CardHeader className="pb-3">
                    <div className="flex min-w-0 flex-wrap items-center justify-between gap-2 md:flex-nowrap">
                      <CardTitle className="text-xl">
                        CH{channel.id}
                      </CardTitle>
                      {/* 직접 정한 이름만 보여 준다. 기본 이름은 CH 번호와 같은 뜻이다. */}
                      {channel.name !== `채널 ${channel.id}` && (
                        <span
                          className="order-last min-w-0 basis-full truncate text-sm text-gray-600 md:order-none md:flex-1 md:basis-0"
                          title={channel.name}
                        >
                          {channel.name}
                        </span>
                      )}
                      {allOff ? (
                        <WifiOff className={`h-5 w-5 shrink-0 ${boardOffline ? 'text-red-500' : 'text-gray-400'}`} />
                      ) : (
                        <Wifi
                          className={`h-5 w-5 shrink-0 ${
                            allOn ? 'text-green-500' : 'text-yellow-500'
                          }`}
                        />
                      )}
                    </div>
                  </CardHeader>
                  <CardContent>
                    <div className="space-y-3">
                      <div className="flex items-center justify-between text-sm">
                        <span className="text-gray-600">Status</span>
                        <span
                          className={`font-semibold ${
                            boardOffline
                              ? 'text-red-600'
                              : allOff
                              ? 'text-gray-500'
                              : allOn
                              ? 'text-green-600'
                              : 'text-yellow-600'
                          }`}
                        >
                          {boardOffline
                            ? '오프라인'
                            : unknown
                            ? '확인 안 됨'
                            : `${onDevices}/${totalDevices} ON`}
                        </span>
                      </div>

                      <div className="grid grid-cols-4 gap-1">
                        {channel.slots.map(device => (
                          <PcSquare
                            key={device.id}
                            device={device}
                            className={`h-8 ${isFiltered && !matches(device, filter, query) ? 'opacity-20' : ''}`}
                          />
                        ))}
                      </div>

                      <div className="text-xs text-gray-500 text-center pt-1">
                        Click to control
                      </div>
                    </div>
                  </CardContent>
                </Card>
              </Link>
            );
          })}
        </div>

        {channels.length > 0 && (
          <div className="mt-4">
            <PcLegend />
          </div>
        )}

        <LiveLogs />
      </div>
    </div>
  );
}