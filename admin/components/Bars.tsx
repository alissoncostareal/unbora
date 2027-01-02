/** Uma barra por periodo, com o numero ao passar o mouse e num texto para leitor de tela. */
export function Bars({ items, label, wide = false }: { items: { key: string; value: number; title: string; alert?: boolean }[]; label: string; wide?: boolean }) {
  const max = Math.max(1, ...items.map((item) => item.value));
  return (
    <div className={wide ? 'flex h-36 items-end gap-2' : 'flex h-36 items-end gap-px'} role="img" aria-label={label}>
      {items.map((item) => (
        <div key={item.key} title={item.title} className={wide ? 'flex h-full min-w-0 flex-1 items-end' : 'flex h-full min-w-0 max-w-10 flex-1 items-end'}>
          <div
            className={item.alert ? 'w-full rounded-t-sm bg-danger' : 'w-full rounded-t-sm bg-ink/75 hover:bg-ink'}
            style={{ height: `${Math.max(item.value ? 2 : 0, (item.value / max) * 100)}%` }}
          />
        </div>
      ))}
    </div>
  );
}
