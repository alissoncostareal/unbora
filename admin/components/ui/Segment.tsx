'use client';

/** Escolha de uma opcao entre poucas. */
export function Segment<T extends string | number>({ options, value, onChange, label }: {
  options: readonly { value: T; label: string }[];
  value: T;
  onChange: (value: T) => void;
  label: string;
}) {
  return (
    <div className="segment max-w-full overflow-x-auto" role="group" aria-label={label}>
      {options.map((option) => (
        <button key={option.value} type="button" aria-pressed={option.value === value} onClick={() => onChange(option.value)} className="shrink-0 whitespace-nowrap">
          {option.label}
        </button>
      ))}
    </div>
  );
}
