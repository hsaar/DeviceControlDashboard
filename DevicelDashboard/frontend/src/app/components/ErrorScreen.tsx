import { Component, ReactNode } from 'react';
import { Link, useLocation } from 'react-router';
import { Button } from './ui/button';

/** 화면을 보여 줄 수 없을 때의 안내. 버튼은 children으로 받는다. */
export function Notice({ title, text, children }: { title: string; text: string; children?: ReactNode }) {
  return (
    <div className="flex min-h-[70vh] flex-col items-center justify-center gap-4 bg-gray-50 p-6 text-center">
      <h1 className="text-xl font-bold text-gray-900">{title}</h1>
      <p className="max-w-md text-gray-700">{text}</p>
      <div className="flex flex-wrap justify-center gap-2">{children}</div>
    </div>
  );
}

export function HomeButton() {
  return (
    <Button asChild variant="outline">
      <Link to="/">대시보드로</Link>
    </Button>
  );
}

interface BoundaryProps {
  children: ReactNode;
  /** 바뀌면 오류를 지우고 다시 그린다. */
  resetKey?: string;
  /** 안내에 "다시 시도" 말고 더 보여 줄 버튼 */
  extra?: ReactNode;
  onRetry?: () => void;
}

/** 안쪽 화면을 그리다가 오류가 나면 빈 화면 대신 안내를 보여 준다. */
export class ErrorBoundary extends Component<BoundaryProps, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  componentDidUpdate(prev: BoundaryProps) {
    if (this.state.failed && prev.resetKey !== this.props.resetKey) this.setState({ failed: false });
  }

  render() {
    if (!this.state.failed) return this.props.children;
    return (
      <div role="alert">
        <Notice
          title="화면을 표시하지 못했습니다."
          text="PC와 자동 예약에는 영향이 없습니다. 다시 시도해도 같으면 페이지를 새로고침하세요."
        >
          <Button onClick={this.props.onRetry ?? (() => this.setState({ failed: false }))}>다시 시도</Button>
          {this.props.extra}
        </Notice>
      </div>
    );
  }
}

/** 화면 하나에서 난 오류가 위쪽 연결 상태까지 가리지 않게 한다. 다른 화면으로 옮기면 풀린다. */
export function PageBoundary({ children }: { children: ReactNode }) {
  const { pathname } = useLocation();
  return (
    <ErrorBoundary resetKey={pathname} extra={pathname !== '/' && <HomeButton />}>
      {children}
    </ErrorBoundary>
  );
}
