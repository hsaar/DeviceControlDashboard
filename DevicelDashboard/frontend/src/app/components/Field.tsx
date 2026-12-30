import { InputHTMLAttributes, useId } from 'react';

export const MIN_PASSWORD = 8; // 서버의 AccountService와 같아야 한다.

type FieldProps = Omit<InputHTMLAttributes<HTMLInputElement>, 'onChange'> & {
  label: string;
  onChange: (value: string) => void;
};

export function Field({ label, onChange, ...input }: FieldProps) {
  const id = useId();
  return (
    <div>
      <label htmlFor={id} className="mb-1 block text-sm font-medium text-gray-700">
        {label}
      </label>
      <input
        id={id}
        required
        className="h-10 w-full rounded-md border border-gray-300 bg-white px-3 text-sm text-gray-900"
        onChange={e => onChange(e.target.value)}
        {...input}
      />
    </div>
  );
}

export function ErrorText({ children }: { children: string }) {
  return (
    <p role="alert" className="mt-1 text-sm text-red-700">
      {children}
    </p>
  );
}

export function messageOf(e: unknown): string {
  return e instanceof Error && e.name === 'Error' ? e.message : '서버에 연결하지 못했습니다.';
}
