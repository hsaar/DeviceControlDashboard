import { useState } from 'react';
import { login, setup } from '../api';
import { Button } from './ui/button';
import { Card, CardContent } from './ui/card';
import { ErrorText, Field, messageOf, MIN_PASSWORD } from './Field';

interface AuthFormProps {
  /** 계정이 하나도 없어 첫 관리자 계정을 만들어야 함 */
  setupRequired: boolean;
  /** 서버 PC에서 접속함 */
  setupAllowed: boolean;
  onDone: () => Promise<void>;
}

/** 로그인 화면. 계정이 없으면 첫 관리자 계정을 만드는 화면이 된다. */
export default function AuthForm({ setupRequired, setupAllowed, onDone }: AuthFormProps) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [repeat, setRepeat] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (setupRequired && password !== repeat) {
      setError('비밀번호가 서로 다릅니다.');
      return;
    }
    setBusy(true);
    setError(null);
    try {
      if (setupRequired) await setup(username, password);
      await login(username, password);
      await onDone();
    } catch (err) {
      setError(messageOf(err));
      await onDone(); // 그 사이 계정이 만들어졌으면 로그인 화면으로 바뀐다.
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="flex min-h-screen items-center justify-center bg-gray-50 p-4">
      <Card className="w-full max-w-sm">
        <CardContent className="py-8">
          <h1 className="text-2xl font-bold text-gray-900">{setupRequired ? '관리자 계정 만들기' : '로그인'}</h1>
          <p className="mt-1 mb-6 text-sm text-gray-600">
            {!setupRequired
              ? 'PC 전원 제어 대시보드'
              : setupAllowed
              ? '아직 계정이 없습니다. 처음 쓸 관리자 계정을 만드세요.'
              : '아직 계정이 없습니다. 첫 계정은 서버 PC에서 http://localhost:8080 으로 접속해 만드세요.'}
          </p>
          {(!setupRequired || setupAllowed) && (
            <form onSubmit={submit} className="space-y-4">
              <Field label="아이디" value={username} onChange={setUsername} autoComplete="username" autoFocus maxLength={30} />
              <Field
                label={setupRequired ? `비밀번호 (${MIN_PASSWORD}자 이상)` : '비밀번호'}
                type="password"
                value={password}
                onChange={setPassword}
                minLength={setupRequired ? MIN_PASSWORD : undefined}
                autoComplete={setupRequired ? 'new-password' : 'current-password'}
              />
              {setupRequired && (
                <Field label="비밀번호 확인" type="password" value={repeat} onChange={setRepeat} autoComplete="new-password" />
              )}
              {error && <ErrorText>{error}</ErrorText>}
              <Button type="submit" disabled={busy} className="h-10 w-full">
                {setupRequired ? '계정 만들기' : '로그인'}
              </Button>
            </form>
          )}
        </CardContent>
      </Card>
    </main>
  );
}
