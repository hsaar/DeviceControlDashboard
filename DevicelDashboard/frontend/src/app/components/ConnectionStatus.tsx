import { Link } from 'react-router';
import { CircleCheck, CircleHelp, CircleX, LoaderCircle } from 'lucide-react';
import { BoardState, Health } from '../api';

type State = 'ok' | 'down' | 'unknown' | 'loading';

const STYLE = {
  ok: { icon: CircleCheck, box: 'border-green-300 bg-green-50 text-green-800' },
  down: { icon: CircleX, box: 'border-red-500 bg-red-600 text-white' },
  unknown: { icon: CircleHelp, box: 'border-gray-300 bg-gray-100 text-gray-500' },
  loading: { icon: LoaderCircle, box: 'border-gray-300 bg-white text-gray-500' },
};

interface ConnectionStatusProps {
  /** undefined: 아직 확인 전, null: 서버에 연결할 수 없음 */
  health: Health | null | undefined;
  boardIds: number[];
  /** 모든 PC를 숨긴 보드: 끊겨도 알리지 않는다. */
  hiddenIds: number[];
}

/** 서버, MySQL, Mosquitto, ESP32 보드 중 어디가 끊겼는지 보여 준다. */
export default function ConnectionStatus({ health, boardIds, hiddenIds }: ConnectionStatusProps) {
  const loading = health === undefined;
  const check = (connected?: boolean): State =>
    loading ? 'loading' : connected === undefined ? 'unknown' : connected ? 'ok' : 'down';

  const server = check(!!health);
  const db = check(health?.dbConnected);
  const mqtt = check(health?.mqttConnected);

  const ids = [...new Set([...boardIds, ...Object.keys(health?.boards ?? {}).map(Number)])]
    .filter(id => !hiddenIds.includes(id))
    .sort((a, b) => a - b);
  const boards = ids.map(id => {
    const state: BoardState = health?.boards[id] ?? 'UNKNOWN';
    return { id, state };
  });
  const lostBoards = boards.filter(b => b.state === 'OFFLINE').map(b => `${b.id}번`);

  const problems: { title: string; help: string }[] = [];
  if (server === 'down') {
    problems.push({
      title: '서버에 연결할 수 없습니다',
      help: '서버 PC와 Spring Boot가 켜져 있는지 확인하세요. 아래 PC 상태는 마지막으로 받은 값입니다.',
    });
  }
  if (db === 'down') {
    problems.push({
      title: 'DB가 연결되지 않습니다',
      help: '서버 PC에서 MySQL이 실행 중인지 확인하세요. 아래 PC 상태는 마지막으로 받은 값입니다.',
    });
  }
  if (mqtt === 'down') {
    problems.push({
      title: 'Mosquitto가 연결되지 않습니다',
      help: '서버 PC에서 Mosquitto가 실행 중인지, application-secret.yaml의 MQTT 비밀번호가 맞는지 확인하세요. 연결될 때까지 모든 보드의 상태를 알 수 없습니다.',
    });
  }
  if (health?.backupFailed) {
    problems.push({
      title: 'DB 백업에 실패했습니다',
      help: '1시간마다 다시 시도합니다. 계속되면 서버 PC의 백업 폴더와 application.yaml의 backup 설정을 확인하세요.',
    });
  }
  if (lostBoards.length > 0) {
    problems.push({
      title: `ESP32 ${lostBoards.join(', ')} 보드가 끊겼습니다`,
      help: '해당 보드의 전원과 Wi-Fi를 확인하세요. 다른 보드는 계속 사용할 수 있습니다.',
    });
  }

  return (
    <section aria-label="연결 상태" className="border-b border-gray-200 bg-white px-4 py-3 md:px-8">
      <div className="mx-auto max-w-7xl space-y-2">
        <div className="flex flex-wrap items-center gap-2 text-sm">
          <span className="w-16 font-semibold text-gray-600">서버 PC</span>
          <Item name="서버" state={server} />
          <Item name="DB" state={db} />
          <Item name="Mosquitto" state={mqtt} />
        </div>
        <div className="flex flex-wrap items-center gap-2 text-sm">
          {boards.length > 0 && <span className="w-16 font-semibold text-gray-600">ESP32</span>}
          {boards.map(({ id, state }) => (
            <Link key={id} to={`/channel/${id}`}>
              <Item
                name={`보드 ${id}`}
                state={loading ? 'loading' : state === 'ONLINE' ? 'ok' : state === 'OFFLINE' ? 'down' : 'unknown'}
                unknownText={mqtt === 'ok' ? '접속 기록 없음' : undefined}
              />
            </Link>
          ))}
        </div>

        {problems.length > 0 && (
          <ul role="alert" className="space-y-1 rounded-md border border-red-300 bg-red-50 px-4 py-3 text-sm text-red-900">
            {problems.map(p => (
              <li key={p.title}>
                <strong>{p.title}.</strong> {p.help}
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}

function Item({ name, state, unknownText = '확인 불가' }: { name: string; state: State; unknownText?: string }) {
  const { icon: Icon, box } = STYLE[state];
  const text = { ok: '연결됨', down: '끊김', unknown: unknownText, loading: '확인 중' }[state];
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-md border px-2.5 py-1 ${box}`}>
      <Icon aria-hidden className="h-4 w-4" />
      <span className="font-semibold">{name}</span>
      <span>{text}</span>
    </span>
  );
}
