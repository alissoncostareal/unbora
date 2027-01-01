/** Uma barra por periodo, com o numero ao passar o mouse e num texto para leitor de tela. */
export function Bars({ items, label }: { items: { key: string; value: number; title: string; alert?: boolean }[]; label: string }) {
  const max = Math.max(1, ...items.map((item) => item.value));
  return (
    <div className="flex h-36 items-end gap-px" role="img" aria-label={label}>
      {items.map((item) => (
        <div key={item.key} title={item.title} className="flex h-full min-w-0 max-w-10 flex-1 items-end">
          <div
            className={item.alert ? 'w-full bg-[#b42318]' : 'w-full bg-[#9a4632]/70'}
            style={{ height: `${Math.max(item.value ? 2 : 0, (item.value / max) * 100)}%` }}
          />
        </div>
      ))}
    </div>
  );
}
