/** Numeros principais de uma tela, lado a lado numa faixa so. */
export function Stats({ items }: { items: { label: string; value: number | string; note?: string }[] }) {
  return (
    <dl className="mb-6 grid grid-cols-2 gap-px overflow-hidden rounded-2xl border border-line bg-line lg:auto-cols-fr lg:grid-flow-col lg:grid-cols-none">
      {items.map((item) => (
        <div key={item.label} className="flex flex-col bg-surface p-5 max-lg:last:odd:col-span-2">
          <dt className="text-sm text-muted">{item.label}</dt>
          <dd className="mt-1 font-display text-3xl font-bold tracking-tight tabular-nums">{item.value}</dd>
          {item.note ? <dd className="mt-1 text-sm text-muted">{item.note}</dd> : null}
        </div>
      ))}
    </dl>
  );
}
