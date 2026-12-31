import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { ArrowLeft } from 'lucide-react';
import {
  Account as User,
  ACCOUNT_LOG_PAGE,
  AccountLog,
  changePassword,
  changeRole,
  createUser,
  deleteUser,
  fetchAccountLogs,
  fetchUsers,
  resetPassword,
  Role,
} from '../api';
import { ErrorText, Field, messageOf, MIN_PASSWORD } from './Field';
import { Button } from './ui/button';
import { Card, CardContent } from './ui/card';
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

export const ROLE_NAME: Record<Role, string> = { ADMIN: '관리자', VIEWER: '조회용' };
const TO_ROLE: Record<Role, string> = { ADMIN: '관리자로', VIEWER: '조회용으로' };

/** 내 비밀번호 변경. 관리자는 다른 계정도 관리한다. */
export default function Account({ username, isAdmin }: { username: string; isAdmin: boolean }) {
  return (
    <div className="min-h-screen bg-gray-50 p-4 md:p-8">
      <div className="mx-auto max-w-3xl space-y-4">
        <Button asChild variant="ghost">
          <Link to="/">
            <ArrowLeft className="mr-2 h-4 w-4" />
            대시보드로
          </Link>
        </Button>
        <h1 className="text-3xl font-bold text-gray-900">계정</h1>
        <MyPassword />
        {isAdmin && <Users me={username} />}
      </div>
    </div>
  );
}

function MyPassword() {
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setDone(false);
    setError(null);
    try {
      await changePassword(current, next);
      setCurrent('');
      setNext('');
      setDone(true);
    } catch (err) {
      setError(messageOf(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Card>
      <CardContent className="py-6">
        <h2 className="mb-4 text-xl font-bold text-gray-900">내 비밀번호 변경</h2>
        <form onSubmit={submit} className="grid gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
          <Field label="현재 비밀번호" type="password" value={current} onChange={setCurrent} autoComplete="current-password" />
          <Field
            label={`새 비밀번호 (${MIN_PASSWORD}자 이상)`}
            type="password"
            value={next}
            onChange={setNext}
            minLength={MIN_PASSWORD}
            autoComplete="new-password"
          />
          <Button type="submit" disabled={busy} className="h-10">
            변경
          </Button>
        </form>
        {error && <ErrorText>{error}</ErrorText>}
        {done && <p role="status" className="mt-2 text-sm text-green-700">변경했습니다. 다른 기기에서는 다시 로그인해야 합니다.</p>}
      </CardContent>
    </Card>
  );
}

function Users({ me }: { me: string }) {
  const [users, setUsers] = useState<User[] | null>(null);
  const [logs, setLogs] = useState<AccountLog[]>([]);
  const [hasMore, setHasMore] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      const [nextUsers, nextLogs] = await Promise.all([fetchUsers(), fetchAccountLogs()]);
      setUsers(nextUsers);
      setLogs(nextLogs);
      setHasMore(nextLogs.length === ACCOUNT_LOG_PAGE);
      setError(null);
    } catch (e) {
      setError(messageOf(e));
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const loadMore = async () => {
    try {
      const older = await fetchAccountLogs(logs[logs.length - 1].id);
      setLogs([...logs, ...older]);
      setHasMore(older.length === ACCOUNT_LOG_PAGE);
      setError(null);
    } catch (e) {
      setError(messageOf(e));
    }
  };

  return (
    <>
    <Card>
      <CardContent className="py-6">
        <h2 className="text-xl font-bold text-gray-900">계정 관리</h2>
        <p className="mt-1 mb-4 text-sm text-gray-600">
          관리자는 PC를 제어하고 설정을 바꿀 수 있습니다. 조회용은 상태와 기록만 볼 수 있습니다.
        </p>
        {error && <ErrorText>{error}</ErrorText>}
        <ul className="divide-y divide-gray-100">
          {users?.map(user => <UserRow key={user.id} user={user} isMe={user.username === me} reload={load} />)}
        </ul>
        <NewUser reload={load} />
      </CardContent>
    </Card>
    <Card>
      <CardContent className="py-6">
        <h2 className="mb-2 text-xl font-bold text-gray-900">계정 변경 기록</h2>
        {logs.length === 0 && <p className="text-sm text-gray-600">아직 기록이 없습니다.</p>}
        <ul className="divide-y divide-gray-100 text-sm">
          {logs.map(log => (
            <li key={log.id} className="flex flex-wrap gap-x-4 py-2">
              <span className="text-gray-600">{log.createdAt.slice(0, 19).replace('T', ' ')}</span>
              <span className="min-w-0 break-words text-gray-900">{describe(log)}</span>
            </li>
          ))}
        </ul>
        {hasMore && (
          <Button variant="outline" size="sm" className="mt-3" onClick={loadMore}>
            이전 기록 더 보기
          </Button>
        )}
      </CardContent>
    </Card>
    </>
  );
}

function describe({ actor, target, action, role }: AccountLog): string {
  const roleName = role && ROLE_NAME[role];
  switch (action) {
    case 'CREATE':
      return actor === target ? `${target}: 첫 관리자 계정 생성` : `${actor}: ${target} 계정 추가 (${roleName})`;
    case 'DELETE':
      return `${actor}: ${target} 계정 삭제`;
    case 'ROLE':
      return `${actor}: ${target} 권한을 ${role && TO_ROLE[role]} 변경`;
    case 'PASSWORD':
      return actor === target ? `${actor}: 내 비밀번호 변경` : `${actor}: ${target} 비밀번호 재설정`;
  }
}

function UserRow({ user, isMe, reload }: { user: User; isMe: boolean; reload: () => Promise<void> }) {
  const [editing, setEditing] = useState(false);
  const [password, setPassword] = useState('');
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const run = async (request: () => Promise<void>, done: () => void) => {
    setError(null);
    setMessage(null);
    try {
      await request();
      done();
    } catch (e) {
      setError(messageOf(e));
    }
  };

  const otherRole: Role = user.role === 'ADMIN' ? 'VIEWER' : 'ADMIN';

  const reset = (e: React.FormEvent) => {
    e.preventDefault();
    run(() => resetPassword(user.id, password), () => {
      setPassword('');
      setEditing(false);
      setMessage('비밀번호를 바꿨습니다.');
      reload();
    });
  };

  return (
    <li className="py-3">
      <div className="flex flex-wrap items-center gap-3">
        <span className="min-w-0 flex-1 truncate font-medium text-gray-900">
          {user.username}
          <span className="ml-2 text-sm font-normal text-gray-600">
            {ROLE_NAME[user.role]}
            {isMe && ' · 나'}
          </span>
        </span>
        {!isMe && (
          <div className="flex flex-wrap gap-2">
            <AlertDialog>
              <AlertDialogTrigger asChild>
                <Button variant="outline" size="sm">권한 변경</Button>
              </AlertDialogTrigger>
              <AlertDialogContent>
                <AlertDialogHeader>
                  <AlertDialogTitle>{user.username} 계정의 권한을 {TO_ROLE[otherRole]} 바꿀까요?</AlertDialogTitle>
                  <AlertDialogDescription>
                    {otherRole === 'ADMIN'
                      ? 'PC 제어, 설정 변경, 계정 관리를 할 수 있게 됩니다.'
                      : '상태와 기록만 볼 수 있게 됩니다.'}{' '}
                    이 계정으로 로그인한 화면은 바로 로그아웃됩니다.
                  </AlertDialogDescription>
                </AlertDialogHeader>
                <AlertDialogFooter>
                  <AlertDialogCancel>취소</AlertDialogCancel>
                  <AlertDialogAction onClick={() => run(() => changeRole(user.id, otherRole), reload)}>
                    변경
                  </AlertDialogAction>
                </AlertDialogFooter>
              </AlertDialogContent>
            </AlertDialog>
            <Button variant="outline" size="sm" onClick={() => setEditing(!editing)}>
              비밀번호 재설정
            </Button>
            <AlertDialog>
              <AlertDialogTrigger asChild>
                <Button variant="outline" size="sm" className="border-red-300 text-red-600 hover:bg-red-100 hover:text-red-700">
                  삭제
                </Button>
              </AlertDialogTrigger>
              <AlertDialogContent>
                <AlertDialogHeader>
                  <AlertDialogTitle>{user.username} 계정을 삭제할까요?</AlertDialogTitle>
                  <AlertDialogDescription>
                    이 계정으로 로그인한 화면은 바로 로그아웃됩니다. 이미 남은 명령 기록은 지워지지 않습니다.
                  </AlertDialogDescription>
                </AlertDialogHeader>
                <AlertDialogFooter>
                  <AlertDialogCancel>취소</AlertDialogCancel>
                  <AlertDialogAction className="bg-red-600 hover:bg-red-700" onClick={() => run(() => deleteUser(user.id), reload)}>
                    삭제
                  </AlertDialogAction>
                </AlertDialogFooter>
              </AlertDialogContent>
            </AlertDialog>
          </div>
        )}
      </div>
      {editing && (
        <form onSubmit={reset} className="mt-3 flex items-end gap-2">
          <div className="flex-1">
            <Field
              label={`${user.username}의 새 비밀번호 (${MIN_PASSWORD}자 이상)`}
              type="password"
              value={password}
              onChange={setPassword}
              minLength={MIN_PASSWORD}
              autoComplete="new-password"
            />
          </div>
          <Button type="submit" className="h-10">저장</Button>
        </form>
      )}
      {message && <p role="status" className="mt-1 text-sm text-green-700">{message}</p>}
      {error && <ErrorText>{error}</ErrorText>}
    </li>
  );
}

function NewUser({ reload }: { reload: () => Promise<void> }) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<Role>('VIEWER');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await createUser(username, password, role);
      setUsername('');
      setPassword('');
      setRole('VIEWER');
      await reload();
    } catch (err) {
      setError(messageOf(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="mt-4 border-t border-gray-200 pt-4">
      <h3 className="mb-3 font-semibold text-gray-900">계정 추가</h3>
      <div className="grid gap-3 sm:grid-cols-[1fr_1fr_auto_auto] sm:items-end">
        <Field label="아이디" value={username} onChange={setUsername} maxLength={30} autoComplete="off" />
        <Field
          label={`비밀번호 (${MIN_PASSWORD}자 이상)`}
          type="password"
          value={password}
          onChange={setPassword}
          minLength={MIN_PASSWORD}
          autoComplete="new-password"
        />
        <label className="text-sm font-medium text-gray-700">
          <span className="mb-1 block">권한</span>
          <select
            className="h-10 w-full rounded-md border border-gray-300 bg-white px-3 text-sm text-gray-900"
            value={role}
            onChange={e => setRole(e.target.value as Role)}
          >
            <option value="VIEWER">조회용</option>
            <option value="ADMIN">관리자</option>
          </select>
        </label>
        <Button type="submit" disabled={busy} className="h-10">추가</Button>
      </div>
      {error && <ErrorText>{error}</ErrorText>}
    </form>
  );
}
